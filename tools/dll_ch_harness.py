#!/usr/bin/env python3
"""
Standalone Unicorn ARM harness for running NavMapPluginMyGlobal.bin directly
outside CERF/WinCE.

Maps the relocated DLL image at 0x44000000..0x44800000, provides stack/heap,
soft-float / CRT / std::string stubs, and mounts a compiled map directory for
Lmore file I/O.
"""

import argparse
import math
import os
import struct
import sys
from unicorn import (
    Uc,
    UC_ARCH_ARM,
    UC_MODE_ARM,
    UC_HOOK_CODE,
    UC_HOOK_MEM_READ_UNMAPPED,
    UC_HOOK_MEM_WRITE_UNMAPPED,
    UC_HOOK_MEM_FETCH_UNMAPPED,
    UC_PROT_ALL,
)
from unicorn.arm_const import (
    UC_ARM_REG_R0,
    UC_ARM_REG_R1,
    UC_ARM_REG_R2,
    UC_ARM_REG_R3,
    UC_ARM_REG_R4,
    UC_ARM_REG_R8,
    UC_ARM_REG_R11,
    UC_ARM_REG_SP,
    UC_ARM_REG_LR,
    UC_ARM_REG_PC,
    UC_ARM_REG_CPSR,
)

DLL_BASE = 0x44000000
DLL_SIZE = 0x01000000  # 16 MB (covers .bss beyond 0x44800000)

STACK_BASE = 0x00800000
STACK_SIZE = 0x00800000
STACK_TOP = 0x00FF0000

HEAP_BASE = 0x10000000
HEAP_SIZE = 0x10000000  # 256 MB

STUB_LOW_BASE = 0x40000000
STUB_LOW_SIZE = 0x00200000  # covers 0x400f.... (coredll) + sentinel
STUB_MID_BASE = 0x43C00000
STUB_MID_SIZE = 0x00400000  # covers 0x43ee.... (CRT / std::string)

SENTINEL_RET = 0x40000000
BX_LR = struct.pack("<I", 0xE12FFF1E)


def u32_to_f64(lo: int, hi: int) -> float:
    return struct.unpack("<d", struct.pack("<II", lo, hi))[0]


def f64_to_u32(val: float) -> tuple[int, int]:
    lo, hi = struct.unpack("<II", struct.pack("<d", val))
    return lo, hi


class DllChHarness:
    def __init__(self, bin_path: str, card_dir: str, trace_ext: bool = False):
        self.card_dir = card_dir
        self.trace_ext = trace_ext
        self.uc = Uc(UC_ARCH_ARM, UC_MODE_ARM)

        # Enable VFP/NEON if any instructions touch VFP
        self.heap_ptr = HEAP_BASE
        self.files: dict[int, object] = {}
        self.next_fd = 0x100

        with open(bin_path, "rb") as f:
            dll_bytes = f.read()
        self.is_pe = dll_bytes[:2] == b"MZ"
        self.iat_info: dict[int, tuple[str, int | str]] = {}
        self.pe_image_base = DLL_BASE
        self.uc.mem_map(DLL_BASE, DLL_SIZE, UC_PROT_ALL)
        if self.is_pe:
            self._load_pe(dll_bytes)
        else:
            if len(dll_bytes) < DLL_SIZE:
                dll_bytes = dll_bytes + b"\x00" * (DLL_SIZE - len(dll_bytes))
            self.uc.mem_write(DLL_BASE, dll_bytes[:DLL_SIZE])

        self.uc.mem_map(STACK_BASE, STACK_SIZE, UC_PROT_ALL)
        self.uc.mem_map(HEAP_BASE, HEAP_SIZE, UC_PROT_ALL)

        self.uc.mem_map(STUB_LOW_BASE, STUB_LOW_SIZE, UC_PROT_ALL)
        self.uc.mem_write(STUB_LOW_BASE, BX_LR * (STUB_LOW_SIZE // 4))

        self.uc.mem_map(STUB_MID_BASE, STUB_MID_SIZE, UC_PROT_ALL)
        self.uc.mem_write(STUB_MID_BASE, BX_LR * (STUB_MID_SIZE // 4))

        self.ext_handlers = {}
        self.dll_hooks = {}
        self.unknown_ext_seen = set()
        self.py_maps: dict[tuple[int, int], int] = {}
        self._register_stubs()
        if self.is_pe:
            self._bind_pe_imports()

        self.uc.hook_add(UC_HOOK_CODE, self._on_code, None, STUB_LOW_BASE, STUB_LOW_BASE + STUB_LOW_SIZE - 1)
        self.uc.hook_add(UC_HOOK_CODE, self._on_code, None, STUB_MID_BASE, 0x43EE8224 - 1)
        self.uc.hook_add(UC_HOOK_CODE, self._on_code, None, 0x43EE8224 + 14 * 4, STUB_MID_BASE + STUB_MID_SIZE - 1)
        self.uc.hook_add(
            UC_HOOK_MEM_READ_UNMAPPED | UC_HOOK_MEM_WRITE_UNMAPPED | UC_HOOK_MEM_FETCH_UNMAPPED,
            self._on_unmapped,
        )

    def malloc(self, size: int) -> int:
        size = max(8, (size + 7) & ~7)
        ptr = self.heap_ptr
        self.heap_ptr += size
        if self.heap_ptr >= HEAP_BASE + HEAP_SIZE:
            raise MemoryError("Harness heap exhausted")
        return ptr

    def read_u32(self, addr: int) -> int:
        return struct.unpack("<I", self.uc.mem_read(addr, 4))[0]

    def write_u32(self, addr: int, val: int) -> None:
        self.uc.mem_write(addr, struct.pack("<I", val & 0xFFFFFFFF))

    def read_cstr(self, addr: int, max_len: int = 512) -> str:
        raw = bytes(self.uc.mem_read(addr, max_len))
        nul = raw.find(b"\x00")
        if nul != -1:
            raw = raw[:nul]
        return raw.decode("utf-8", errors="replace")

    def alloc_cstr(self, s: str) -> int:
        b = s.encode("utf-8") + b"\x00"
        ptr = self.malloc(len(b))
        self.uc.mem_write(ptr, b)
        return ptr

    def _register_stubs(self) -> None:
        # CRT / memory
        self.ext_handlers[0x43EE7EC4] = self._stub_malloc
        self.ext_handlers[0x43EC9814] = self._stub_malloc
        self.ext_handlers[0x43EE7EE4] = self._stub_free
        self.ext_handlers[0x43EE7EB4] = self._stub_free
        self.ext_handlers[0x43EC982C] = self._stub_free
        self.ext_handlers[0x43EE7EE0] = self._stub_memset
        self.ext_handlers[0x43EE7ED0] = self._stub_memcpy
        self.ext_handlers[0x43EE7ED4] = self._stub_memcpy
        self.ext_handlers[0x43EE7BB4] = self._stub_log

        # Soft-float (coredll.dll 0x400f....)
        self.ext_handlers[0x400F68F0] = self._stub_adddf3
        self.ext_handlers[0x400F6904] = self._stub_subdf3
        self.ext_handlers[0x400F6918] = self._stub_muldf3
        self.ext_handlers[0x400F692C] = self._stub_divdf3
        self.ext_handlers[0x400F69B4] = self._stub_fixdfsi
        self.ext_handlers[0x400F6974] = self._stub_floatsidf
        self.ext_handlers[0x400F6E98] = self._stub_ltdf2
        self.ext_handlers[0x400F6EE8] = self._stub_gedf2
        self.ext_handlers[0x400F6E2C] = self._stub_gtdf2
        self.ext_handlers[0x400F6E70] = self._stub_ledf2
        self.ext_handlers[0x400F6984] = lambda: self.uc.reg_write(
            UC_ARM_REG_R0, struct.unpack("<I", struct.pack("<f", float(self.uc.reg_read(UC_ARM_REG_R0))))[0]
        )
        self.ext_handlers[0x400F68C8] = self._stub_mulsf3
        self.ext_handlers[0x400F69C4] = self._stub_fixunssfsi
        self.ext_handlers[0x400783E4] = self._stub_rt_udiv
        self.ext_handlers[0x4007839C] = self._stub_rt_lsr64
        self.ext_handlers[0x40082810] = self._stub_qsort
        self.ext_handlers[0x400F3BA4] = self._stub_tan
        self.ext_handlers[0x400F2F4C] = self._stub_log_df
        self.ext_handlers[0x400F35F0] = self._stub_floor_df
        self.ext_handlers[0x400F5FEC] = self._stub_cos_df
        self.ext_handlers[0x400F38A8] = self._stub_sin_df
        self.ext_handlers[0x400F26D8] = self._stub_acos_df
        self.ext_handlers[0x400F3498] = self._stub_sqrt_df

        # std::string / C++ helpers (0x43ee.... / 0x43eb.... / 0x4008....)
        self.ext_handlers[0x4008362C] = self._stub_str_copy
        self.ext_handlers[0x43EE8260] = self._stub_str_append_cstr
        self.ext_handlers[0x43EE8264] = self._stub_str_append_cstr
        self.ext_handlers[0x43EE7FC8] = self._stub_str_dtor
        self.ext_handlers[0x43EE7FCC] = self._stub_str_dtor
        self.ext_handlers[0x43EB5C1C] = self._stub_str_init
        self.ext_handlers[0x43EB64D4] = self._stub_str_dtor
        self.ext_handlers[0x43EB77D0] = self._stub_str_assign_len
        self.ext_handlers[0x43EE7E64] = self._stub_strlen
        self.ext_handlers[0x43EE8094] = self._stub_throw
        self.ext_handlers[0x43EE81F4] = lambda: self.uc.reg_write(UC_ARM_REG_R0, 0)  # atexit
        self.ext_handlers[0x43EE7CB4] = self._stub_read_file
        self.ext_handlers[0x43EE8314] = self._stub_atoi
        self.ext_handlers[0x43EE82E4] = self._stub_strcmp
        self.ext_handlers[0x43EE80D4] = self._stub_sprintf
        self.ext_handlers[0x43EE8214] = lambda: None
        self.ext_handlers[0x43FC8F2C] = self._stub_str_init
        self.ext_handlers[0x43F850A4] = self._stub_str_init
        self.ext_handlers[0x43F84818] = lambda: self.uc.reg_write(UC_ARM_REG_R0, self.malloc(64))
        self.ext_handlers[0x43F0CF00] = self._stub_rb_rrotate
        self.ext_handlers[0x43F0E4CC] = self._stub_rb_lrotate
        self.ext_handlers[0x43F7234C] = self._stub_map_find_miss
        self.ext_handlers[0x43EE06E4] = lambda: None

        # Native ARM __eh_vec_ctor_iterator at 0x43EE8224
        eh_ctor_code = struct.pack(
            "<11I",
            0xE92D40F0,  # push {r4, r5, r6, r7, lr}
            0xE1A04000,  # mov r4, r0
            0xE1A05001,  # mov r5, r1
            0xE1A06002,  # mov r6, r2
            0xE1A07003,  # mov r7, r3
            0xE3560000,  # cmp r6, #0
            0xDA000005,  # ble +20 (done -> pop)
            0xE1A00004,  # mov r0, r4
            0xE1A0E00F,  # mov lr, pc
            0xE12FFF17,  # bx r7
            0xE0844005,  # add r4, r4, r5
        ) + struct.pack(
            "<3I",
            0xE2466001,  # sub r6, r6, #1
            0xEAFFFFF7,  # b -36 (loop)
            0xE8BD80F0,  # pop {r4, r5, r6, r7, pc}
        )
        self.uc.mem_write(0x43EE8224, eh_ctor_code)

        # Hook DLL file-I/O wrappers directly to host filesystem
        if self.is_pe:
            self.hook_dll(DLL_BASE + 0x00019814, lambda _h: self._ret_from_dll(self.malloc(self.uc.reg_read(UC_ARM_REG_R0))))
            self.hook_dll(DLL_BASE + 0x0001982C, lambda _h: self._ret_from_dll(0))
            self.hook_dll(DLL_BASE + 0x003FA8B0, self._dll_open_file)
            self.hook_dll(DLL_BASE + 0x003FAA28, self._dll_close_file)
            self.hook_dll(DLL_BASE + 0x003FAAF0, self._dll_get_file_size)
            self.hook_dll(DLL_BASE + 0x003FAD44, self._dll_seek_file)
            self.hook_dll(DLL_BASE + 0x003FAE24, self._dll_read_file)
        else:
            self.hook_dll(0x442AA8B0, self._dll_open_file)
            self.hook_dll(0x442AAA28, self._dll_close_file)
            self.hook_dll(0x442AAAF0, self._dll_get_file_size)
            self.hook_dll(0x442AAD44, self._dll_seek_file)
            self.hook_dll(0x442AAE24, self._dll_read_file)
            # Stubs for paged-out helpers in dump
            self.hook_dll(0x4425D2F4, self._dll_map_insert)
            self.hook_dll(0x4426B824, self._dll_shape_get_point0)
            self.hook_dll(0x44269290, self._dll_skip_to_9294)
            self.hook_dll(0x44269298, self._dll_alloc80)
            self.hook_dll(0x440A3E00, self._dll_copy_range)
            self.hook_dll(0x440A4590, self._dll_uninit_copy)
            self.hook_dll(0x440A4CF0, self._dll_vec_clear)
            self.hook_dll(0x440A5284, self._dll_vec_copy)
            self.hook_dll(0x442723D4, self._dll_lazy_init_map_head)
            self.hook_dll(0x44273940, self._dll_get_cell_enter)
            self.hook_dll(0x44273B7C, self._dll_get_cell_exit)
        self.cell_cache: dict[int, int] = {}
        self._cell_pending: list[tuple[int, int]] = []

    def _load_pe(self, pe_bytes: bytes) -> None:
        pe_off = struct.unpack_from("<I", pe_bytes, 0x3C)[0]
        nsec = struct.unpack_from("<H", pe_bytes, pe_off + 6)[0]
        opt_sz = struct.unpack_from("<H", pe_bytes, pe_off + 20)[0]
        opt_off = pe_off + 24
        self.pe_image_base = struct.unpack_from("<I", pe_bytes, opt_off + 28)[0]
        hdr_sz = struct.unpack_from("<I", pe_bytes, opt_off + 60)[0]
        img_sz = struct.unpack_from("<I", pe_bytes, opt_off + 56)[0]
        if img_sz > DLL_SIZE:
            raise ValueError(f"PE SizeOfImage 0x{img_sz:x} exceeds DLL_SIZE 0x{DLL_SIZE:x}")
        img = bytearray(img_sz)
        img[:hdr_sz] = pe_bytes[:hdr_sz]
        sec_off = opt_off + opt_sz
        for i in range(nsec):
            _, vsz, va, rsz, roff = struct.unpack_from("<8sIIII", pe_bytes, sec_off + i * 40)
            copy_sz = min(rsz, vsz if vsz else rsz)
            if copy_sz > 0 and roff > 0:
                img[va : va + copy_sz] = pe_bytes[roff : roff + copy_sz]
        # Apply base relocations (delta = DLL_BASE - pe_image_base)
        delta = (DLL_BASE - self.pe_image_base) & 0xFFFFFFFF
        reloc_rva, reloc_sz = struct.unpack_from("<II", pe_bytes, opt_off + 96 + 5 * 8)
        if delta != 0 and reloc_rva and reloc_sz:
            pos = reloc_rva
            end = reloc_rva + reloc_sz
            while pos + 8 <= end:
                blk_rva, blk_sz = struct.unpack_from("<II", img, pos)
                if blk_sz < 8:
                    break
                cnt = (blk_sz - 8) // 2
                for j in range(cnt):
                    entry = struct.unpack_from("<H", img, pos + 8 + j * 2)[0]
                    rtype = entry >> 12
                    roff_in_page = entry & 0xFFF
                    if rtype == 3:  # IMAGE_REL_BASED_HIGHLOW
                        t = blk_rva + roff_in_page
                        val = struct.unpack_from("<I", img, t)[0]
                        struct.pack_into("<I", img, t, (val + delta) & 0xFFFFFFFF)
                pos += blk_sz
        # Populate IAT slots with unique stub addresses in STUB_LOW_BASE + 0x1000..
        imp_rva, imp_sz = struct.unpack_from("<II", pe_bytes, opt_off + 96 + 1 * 8)
        stub_cursor = STUB_LOW_BASE + 0x1000
        if imp_rva and imp_sz:
            pos = imp_rva
            while True:
                ilt, _, _, name_rva, iat_rva = struct.unpack_from("<5I", img, pos)
                if name_rva == 0:
                    break
                nul = img.find(b"\x00", name_rva)
                dll_name = bytes(img[name_rva:nul]).decode("ascii", errors="replace")
                tbl = ilt or iat_rva
                idx = 0
                while True:
                    val = struct.unpack_from("<I", img, tbl + idx * 4)[0]
                    if val == 0:
                        break
                    if val & 0x80000000:
                        sym: int | str = val & 0xFFFF
                    else:
                        s_nul = img.find(b"\x00", val + 2)
                        sym = bytes(img[val + 2 : s_nul]).decode("ascii", errors="replace")
                    struct.pack_into("<I", img, iat_rva + idx * 4, stub_cursor)
                    self.iat_info[stub_cursor] = (dll_name, sym)
                    stub_cursor += 4
                    idx += 1
                pos += 20
        self.uc.mem_write(DLL_BASE, bytes(img))

    def _bind_pe_imports(self) -> None:
        # Map known WinCE COREDLL ordinals / names to harness stubs; log unknown ones if hit.
        for stub_addr, (dll_name, sym) in self.iat_info.items():
            if dll_name.upper() != "COREDLL.DLL":
                continue
            # Common WinCE 6 ARM COREDLL ordinals (populated as needed)
            ord_map = {
                1041: self._stub_malloc,   # malloc
                1018: self._stub_free,     # free
                1045: self._stub_memset,   # memset
                1043: self._stub_memcpy,   # memcpy
                1044: self._stub_memcpy,   # memcpy (WinCE6)
                1059: self._stub_strlen,   # strlen
                1068: self._stub_strlen,   # strlen (WinCE6)
                2008: self._stub_rt_udiv,  # __rt_udiv
                2010: self._stub_rt_lsr64, # __rt_srsh
                2652: self._stub_memcpy_s, # memcpy_s
                2653: self._stub_memcpy_s, # memmove_s
                170: self._stub_win32_read_file,  # ReadFile
                1049: lambda: self.uc.reg_write(UC_ARM_REG_R0, 0),  # atexit / onexit
                1054: lambda: self.uc.reg_write(UC_ARM_REG_R0, self.malloc(max(8, self.uc.reg_read(UC_ARM_REG_R1)))),  # realloc
                2052: lambda: self.uc.reg_write(
                    UC_ARM_REG_R0, struct.unpack("<I", struct.pack("<f", float(self.uc.reg_read(UC_ARM_REG_R0))))[0]
                ),  # __utos
                2026: self._stub_mulsf3,   # __muls
                2018: self._stub_fixunssfsi,  # __stou
                2029: self._stub_ltdf2,    # __ltd
                2031: self._stub_ledf2,    # __led
                2037: self._stub_gtdf2,    # __gtd
                2041: self._stub_eqdf2,    # __eqd
                2027: self._stub_muldf3,   # __muld
                2016: self._stub_subdf3,   # __subd
                2048: self._stub_divdf3,   # __divd
                2053: self._stub_adddf3,   # __addd
                2046: self._stub_fixdfsi,  # __dtoi
                1009: self._stub_exp_df,   # exp
                991: self._stub_atan_df,   # atan
                1013: self._stub_floor_df, # floor
                1058: self._stub_sin_df,   # sin
                1004: self._stub_cos_df,   # cos
                989: self._stub_acos_df,   # acos
                1060: self._stub_sqrt_df,  # sqrt
                2033: self._stub_floatsidf,  # __itod
                1047: self._stub_memset,   # memset (WinCE6)
                1057: self._stub_strcmp,   # strcmp
                1065: self._stub_strcmp,   # strcmp (WinCE6)
                1066: self._stub_strcpy,   # strcpy
                1063: self._stub_strcat,   # strcat
                1001: self._stub_atoi,     # atoi
                1052: self._stub_qsort,    # qsort
                993: self._stub_atoi,      # atoi (WinCE6)
                1056: self._stub_sprintf,  # sprintf
                719: self._stub_sprintf,   # sprintf (WinCE6)
            }
            if isinstance(sym, int) and sym == 1576:
                self.ext_handlers[stub_addr] = lambda: self.uc.reg_write(UC_ARM_REG_PC, 0x43EE8224)
                continue
            if isinstance(sym, int) and sym in ord_map:
                self.ext_handlers[stub_addr] = ord_map[sym]

    def _dll_second_index_lookup(self, _h) -> None:
        # r0=second_index_obj, r1=rec_id_lo, r2=rec_id_hi, r3=out_36b
        rec_id = self.uc.reg_read(UC_ARM_REG_R1)
        out_ptr = self.uc.reg_read(UC_ARM_REG_R3)
        sec_path = os.path.join(self.card_dir, "Data", "lmore_data", "second_index.binary")
        with open(sec_path, "rb") as f:
            f.seek(rec_id * 32)
            rec = f.read(32)
        if len(rec) < 32:
            self._ret_from_dll(0)
            return
        code_lo, code_hi, data_off, data_len, sh_off, sh_len, at_off, at_len = struct.unpack("<8I", rec)
        self.write_u32(out_ptr + 0, sh_off)
        self.write_u32(out_ptr + 4, sh_len)
        self.write_u32(out_ptr + 8, at_off)
        self.write_u32(out_ptr + 12, at_len)
        self.write_u32(out_ptr + 16, code_lo)
        self.write_u32(out_ptr + 20, code_hi)
        self.write_u32(out_ptr + 24, rec_id)
        self.write_u32(out_ptr + 28, data_off)
        self.write_u32(out_ptr + 32, data_len)
        self._ret_from_dll(1)

    def _dll_skip_to_9294(self, _h) -> None:
        self.uc.reg_write(UC_ARM_REG_PC, 0x44269294)

    def _dll_alloc80(self, _h) -> None:
        p = self.malloc(80)
        self.uc.mem_write(p, b"\x00" * 80)
        self.uc.reg_write(UC_ARM_REG_R0, p)
        self.uc.reg_write(UC_ARM_REG_PC, 0x4426929C)

    def _dll_uninit_copy(self, _h) -> None:
        first = self.uc.reg_read(UC_ARM_REG_R1)
        last = self.uc.reg_read(UC_ARM_REG_R2)
        dst = self.uc.reg_read(UC_ARM_REG_R3)
        n = (last - first) & 0xFFFFFFFF
        if first != 0 and 0 < n < 0x1000000:
            self.uc.mem_write(dst, bytes(self.uc.mem_read(first, n)))
        self._ret_from_dll(dst + n)

    def _dll_vec_clear(self, _h) -> None:
        v = self.uc.reg_read(UC_ARM_REG_R0)
        self.write_u32(v + 8, self.read_u32(v + 4))
        self._ret_from_dll(0)

    def _dll_vec_copy(self, _h) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R1)
        b_ptr = self.read_u32(src + 4)
        e_ptr = self.read_u32(src + 8)
        self.write_u32(dst + 0, self.read_u32(src + 0))
        n = (e_ptr - b_ptr) & 0xFFFFFFFF
        if b_ptr != 0 and 0 < n < 0x100000:
            nb = self.malloc(n)
            self.uc.mem_write(nb, bytes(self.uc.mem_read(b_ptr, n)))
            self.write_u32(dst + 4, nb)
            self.write_u32(dst + 8, nb + n)
            self.write_u32(dst + 12, nb + n)
        else:
            self.write_u32(dst + 4, 0)
            self.write_u32(dst + 8, 0)
            self.write_u32(dst + 12, 0)
        self._ret_from_dll(dst)

    def _dll_get_cell_enter(self, _h) -> None:
        rec_id = self.uc.reg_read(UC_ARM_REG_R1)
        out_ptr = self.uc.reg_read(UC_ARM_REG_R2)
        cached = self.cell_cache.get(rec_id)
        if cached is not None:
            self.write_u32(out_ptr, cached)
            self._ret_from_dll(1)
            return
        self._cell_pending.append((rec_id, out_ptr))

    def _dll_get_cell_exit(self, _h) -> None:
        if self._cell_pending:
            rec_id, out_ptr = self._cell_pending.pop()
            cell = self.read_u32(out_ptr)
            if cell != 0:
                clone = self.malloc(64)
                self.uc.mem_write(clone, bytes(self.uc.mem_read(cell, 48)))
                self.write_u32(out_ptr, clone)
                self.cell_cache[rec_id] = clone

    def _dll_lazy_init_map_head(self, _h) -> None:
        m = self.uc.reg_read(UC_ARM_REG_R0)
        if m != 0 and self.read_u32(m + 4) == 0:
            head = self.malloc(64)
            self.uc.mem_write(head, b"\x00" * 64)
            self.write_u32(head + 0, head)
            self.write_u32(head + 4, head)
            self.write_u32(head + 8, head)
            self.uc.mem_write(head + 56, b"\x01\x01")
            self.write_u32(m + 4, head)

    def _dll_copy_range(self, _h) -> None:
        src = self.uc.reg_read(UC_ARM_REG_R0)
        src_end = self.uc.reg_read(UC_ARM_REG_R1)
        dst = self.uc.reg_read(UC_ARM_REG_R2)
        n = (src_end - src) & 0xFFFFFFFF
        if 0 < n < 0x1000000:
            self.uc.mem_write(dst, bytes(self.uc.mem_read(src, n)))
        self._ret_from_dll(dst + n)

    def _dll_shape_get_point0(self, _h) -> None:
        r0 = self.uc.reg_read(UC_ARM_REG_R0)
        r2 = self.uc.reg_read(UC_ARM_REG_R2)
        self.write_u32(r2 + 0, self.read_u32(r0 + 0))
        self.write_u32(r2 + 4, self.read_u32(r0 + 4))
        self.write_u32(r2 + 12, self.read_u32(r0 + 8))
        self.write_u32(r2 + 16, self.read_u32(r0 + 12))
        self.write_u32(r2 + 20, self.read_u32(r0 + 16))
        self.write_u32(r2 + 24, self.read_u32(r0 + 20))
        self.uc.reg_write(UC_ARM_REG_PC, 0x4426B828)

    def _stub_malloc(self) -> None:
        sz = self.uc.reg_read(UC_ARM_REG_R0)
        self.uc.reg_write(UC_ARM_REG_R0, self.malloc(sz))

    def _stub_free(self) -> None:
        pass

    def _stub_memset(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        val = self.uc.reg_read(UC_ARM_REG_R1) & 0xFF
        cnt = self.uc.reg_read(UC_ARM_REG_R2)
        if cnt > 0:
            self.uc.mem_write(dst, bytes([val]) * cnt)
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_memcpy(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R1)
        cnt = self.uc.reg_read(UC_ARM_REG_R2)
        if cnt > 0 and src != 0:
            self.uc.mem_write(dst, bytes(self.uc.mem_read(src, cnt)))
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_memcpy_s(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R2)
        cnt = self.uc.reg_read(UC_ARM_REG_R3)
        if cnt > 0 and src != 0:
            self.uc.mem_write(dst, bytes(self.uc.mem_read(src, cnt)))
        self.uc.reg_write(UC_ARM_REG_R0, 0)

    def _stub_win32_read_file(self) -> None:
        fd = self.uc.reg_read(UC_ARM_REG_R0)
        buf = self.uc.reg_read(UC_ARM_REG_R1)
        nbytes = self.uc.reg_read(UC_ARM_REG_R2)
        bytes_read_ptr = self.uc.reg_read(UC_ARM_REG_R3)
        f = self.files.get(fd)
        if f is None:
            if bytes_read_ptr:
                self.write_u32(bytes_read_ptr, 0)
            self.uc.reg_write(UC_ARM_REG_R0, 0)
            return
        data = f.read(nbytes)
        if data:
            self.uc.mem_write(buf, data)
        if bytes_read_ptr:
            self.write_u32(bytes_read_ptr, len(data))
        self.uc.reg_write(UC_ARM_REG_R0, 1)

    def _stub_log(self) -> None:
        r0 = self.uc.reg_read(UC_ARM_REG_R0)
        try:
            print(f"[DLL_LOG] {self.read_cstr(r0)}")
        except Exception:
            print(f"[DLL_LOG] r0=0x{r0:08x}")

    def _stub_adddf3(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        lo, hi = f64_to_u32(a + b)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_subdf3(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        lo, hi = f64_to_u32(a - b)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_muldf3(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        lo, hi = f64_to_u32(a * b)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_divdf3(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        res = (a / b) if b != 0.0 else 0.0
        lo, hi = f64_to_u32(res)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_fixdfsi(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        self.uc.reg_write(UC_ARM_REG_R0, int(a) & 0xFFFFFFFF)

    def _stub_floatsidf(self) -> None:
        val = struct.unpack("<i", struct.pack("<I", self.uc.reg_read(UC_ARM_REG_R0)))[0]
        lo, hi = f64_to_u32(float(val))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_ltdf2(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        self.uc.reg_write(UC_ARM_REG_R0, 1 if a < b else 0)

    def _stub_eqdf2(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        self.uc.reg_write(UC_ARM_REG_R0, 1 if a == b else 0)

    def _stub_ledf2(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        self.uc.reg_write(UC_ARM_REG_R0, 1 if a <= b else 0)

    def _stub_gtdf2(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        self.uc.reg_write(UC_ARM_REG_R0, 1 if a > b else 0)

    def _stub_mulsf3(self) -> None:
        a = struct.unpack("<f", struct.pack("<I", self.uc.reg_read(UC_ARM_REG_R0)))[0]
        b = struct.unpack("<f", struct.pack("<I", self.uc.reg_read(UC_ARM_REG_R1)))[0]
        self.uc.reg_write(UC_ARM_REG_R0, struct.unpack("<I", struct.pack("<f", a * b))[0])

    def _stub_fixunssfsi(self) -> None:
        a = struct.unpack("<f", struct.pack("<I", self.uc.reg_read(UC_ARM_REG_R0)))[0]
        self.uc.reg_write(UC_ARM_REG_R0, max(0, int(a)) & 0xFFFFFFFF)

    def _stub_rt_udiv(self) -> None:
        div = self.uc.reg_read(UC_ARM_REG_R0)
        num = self.uc.reg_read(UC_ARM_REG_R1)
        self.uc.reg_write(UC_ARM_REG_R0, (num // div) & 0xFFFFFFFF if div else 0xFFFFFFFF)

    def alloc_std_string(self, s: str) -> int:
        cstr = self.alloc_cstr(s)
        obj = self.malloc(16)
        self.write_u32(obj, cstr)
        self.write_u32(obj + 4, len(s))
        self.write_u32(obj + 8, len(s) + 1)
        return obj

    def _stub_rb_lrotate(self) -> None:
        tree = self.uc.reg_read(UC_ARM_REG_R0)
        x = self.uc.reg_read(UC_ARM_REG_R1)
        head = self.read_u32(tree + 4)
        y = self.read_u32(x + 8)
        yl = self.read_u32(y + 0)
        self.write_u32(x + 8, yl)
        if yl and self.uc.mem_read(yl + 57, 1)[0] == 0:
            self.write_u32(yl + 4, x)
        px = self.read_u32(x + 4)
        self.write_u32(y + 4, px)
        if x == self.read_u32(head + 4):
            self.write_u32(head + 4, y)
        elif x == self.read_u32(px + 0):
            self.write_u32(px + 0, y)
        else:
            self.write_u32(px + 8, y)
        self.write_u32(y + 0, x)
        self.write_u32(x + 4, y)

    def _stub_rb_rrotate(self) -> None:
        tree = self.uc.reg_read(UC_ARM_REG_R0)
        x = self.uc.reg_read(UC_ARM_REG_R1)
        head = self.read_u32(tree + 4)
        y = self.read_u32(x + 0)
        yr = self.read_u32(y + 8)
        self.write_u32(x + 0, yr)
        if yr and self.uc.mem_read(yr + 57, 1)[0] == 0:
            self.write_u32(yr + 4, x)
        px = self.read_u32(x + 4)
        self.write_u32(y + 4, px)
        if x == self.read_u32(head + 4):
            self.write_u32(head + 4, y)
        elif x == self.read_u32(px + 8):
            self.write_u32(px + 8, y)
        else:
            self.write_u32(px + 0, y)
        self.write_u32(y + 8, x)
        self.write_u32(x + 4, y)

    def _stub_gedf2(self) -> None:
        a = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        b = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3))
        self.uc.reg_write(UC_ARM_REG_R0, 1 if a >= b else 0)

    def _stub_qsort(self) -> None:
        base = self.uc.reg_read(UC_ARM_REG_R0)
        nmemb = self.uc.reg_read(UC_ARM_REG_R1)
        size = self.uc.reg_read(UC_ARM_REG_R2)
        cmp_fn = self.uc.reg_read(UC_ARM_REG_R3)
        if nmemb > 1 and size == 4:
            vals = list(struct.unpack(f"<{nmemb}i", bytes(self.uc.mem_read(base, nmemb * 4))))
            vals.sort()
            self.uc.mem_write(base, struct.pack(f"<{nmemb}i", *vals))
        elif nmemb > 1:
            raise RuntimeError(f"Unsupported qsort size={size} cmp=0x{cmp_fn:08x}")

    def _stub_tan(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.tan(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_log_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.log(x) if x > 0.0 else 0.0)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_exp_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.exp(max(-700.0, min(700.0, x))))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_atan_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.atan(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_floor_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.floor(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_cos_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.cos(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_sin_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.sin(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_acos_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        x = max(-1.0, min(1.0, x))
        lo, hi = f64_to_u32(math.acos(x))
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_sqrt_df(self) -> None:
        x = u32_to_f64(self.uc.reg_read(UC_ARM_REG_R0), self.uc.reg_read(UC_ARM_REG_R1))
        lo, hi = f64_to_u32(math.sqrt(x) if x > 0.0 else 0.0)
        self.uc.reg_write(UC_ARM_REG_R0, lo)
        self.uc.reg_write(UC_ARM_REG_R1, hi)

    def _stub_rt_lsr64(self) -> None:
        lo = self.uc.reg_read(UC_ARM_REG_R0)
        hi = self.uc.reg_read(UC_ARM_REG_R1)
        sh = self.uc.reg_read(UC_ARM_REG_R2) & 63
        res = ((hi << 32) | lo) >> sh
        self.uc.reg_write(UC_ARM_REG_R0, res & 0xFFFFFFFF)
        self.uc.reg_write(UC_ARM_REG_R1, (res >> 32) & 0xFFFFFFFF)

    def _stub_str_copy(self) -> None:
        # strcpy(dst, src)
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R1)
        s = self.read_cstr(src) if src else ""
        self.uc.mem_write(dst, s.encode("utf-8") + b"\x00")
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_str_append_cstr(self) -> None:
        # strcat(dst, src)
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R1)
        cur = self.read_cstr(dst)
        add = self.read_cstr(src) if src else ""
        self.uc.mem_write(dst, (cur + add).encode("utf-8") + b"\x00")
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_str_dtor(self) -> None:
        pass

    def _stub_map_find_miss(self) -> None:
        m = self.uc.reg_read(UC_ARM_REG_R0)
        out_it = self.uc.reg_read(UC_ARM_REG_R1)
        key_ptr = self.uc.reg_read(UC_ARM_REG_R2)
        key = self.read_u32(key_ptr) if key_ptr else 0
        node_ptr = self.py_maps.get((m, key), self.read_u32(m + 4))
        self.write_u32(out_it, m)
        self.write_u32(out_it + 4, node_ptr)
        self.uc.reg_write(UC_ARM_REG_R0, out_it)

    def _dll_map_insert(self, _h) -> None:
        m = self.uc.reg_read(UC_ARM_REG_R0)
        out_pair = self.uc.reg_read(UC_ARM_REG_R1)
        kv_ptr = self.uc.reg_read(UC_ARM_REG_R2)
        key = self.read_u32(kv_ptr)
        val = self.read_u32(kv_ptr + 4)
        node_ptr = self.py_maps.get((m, key))
        inserted = 0
        if node_ptr is None:
            node_ptr = self.malloc(24)
            self.write_u32(node_ptr + 12, key)
            self.write_u32(node_ptr + 16, val)
            self.py_maps[(m, key)] = node_ptr
            inserted = 1
        self.write_u32(out_pair, m)
        self.write_u32(out_pair + 4, node_ptr)
        self.uc.mem_write(out_pair + 8, bytes([inserted]))
        self._ret_from_dll(out_pair)

    def _stub_str_init(self) -> None:
        this = self.uc.reg_read(UC_ARM_REG_R0)
        self.uc.mem_write(this, b"\x00" * 16)
        self.uc.reg_write(UC_ARM_REG_R0, this)

    def _stub_str_assign_len(self) -> None:
        this = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.uc.reg_read(UC_ARM_REG_R1)
        ln = self.uc.reg_read(UC_ARM_REG_R2)
        raw = bytes(self.uc.mem_read(src, ln)) if (src and ln > 0) else b""
        ptr = self.malloc(len(raw) + 1)
        self.uc.mem_write(ptr, raw + b"\x00")
        self.write_u32(this, ptr)
        self.write_u32(this + 4, len(raw))
        self.write_u32(this + 8, len(raw) + 1)
        self.uc.reg_write(UC_ARM_REG_R0, this)

    def _stub_strlen(self) -> None:
        p = self.uc.reg_read(UC_ARM_REG_R0)
        s = self.read_cstr(p) if p else ""
        self.uc.reg_write(UC_ARM_REG_R0, len(s))

    def _stub_eh_vec_ctor(self) -> None:
        arr = self.uc.reg_read(UC_ARM_REG_R0)
        sz = self.uc.reg_read(UC_ARM_REG_R1)
        cnt = self.uc.reg_read(UC_ARM_REG_R2)
        ctor = self.uc.reg_read(UC_ARM_REG_R3)
        if sz * cnt > 0:
            self.uc.mem_write(arr, b"\x00" * (sz * cnt))
        if ctor != 0x44264B94:
            print(f"[WARN] eh_vec_ctor non-trivial ctor=0x{ctor:08x} arr=0x{arr:08x} sz={sz} cnt={cnt}")

    def _stub_sprintf(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        fmt = self.read_cstr(self.uc.reg_read(UC_ARM_REG_R1))
        args = [self.uc.reg_read(UC_ARM_REG_R2), self.uc.reg_read(UC_ARM_REG_R3)]
        sp = self.uc.reg_read(UC_ARM_REG_SP)
        for i in range(4):
            args.append(self.read_u32(sp + i * 4))
        out = []
        ai = 0
        i = 0
        while i < len(fmt):
            if fmt[i] == "%" and i + 1 < len(fmt):
                if fmt[i + 1] == "%":
                    out.append("%")
                    i += 2
                    continue
                j = i + 1
                while j < len(fmt) and fmt[j] in "0123456789.-+ #lh":
                    j += 1
                spec = fmt[j] if j < len(fmt) else ""
                v = args[ai] if ai < len(args) else 0
                ai += 1
                if spec in ("d", "i"):
                    sv = struct.unpack("<i", struct.pack("<I", v))[0]
                    out.append(str(sv))
                elif spec == "u":
                    out.append(str(v))
                elif spec in ("x", "X"):
                    out.append(f"{v:x}" if spec == "x" else f"{v:X}")
                elif spec == "s":
                    out.append(self.read_cstr(v) if v else "(null)")
                else:
                    out.append(fmt[i : j + 1])
                i = j + 1
            else:
                out.append(fmt[i])
                i += 1
        res = "".join(out).encode("utf-8")
        self.uc.mem_write(dst, res + b"\x00")
        self.uc.reg_write(UC_ARM_REG_R0, len(res))

    def _stub_strcmp(self) -> None:
        a = self.read_cstr(self.uc.reg_read(UC_ARM_REG_R0))
        b = self.read_cstr(self.uc.reg_read(UC_ARM_REG_R1))
        self.uc.reg_write(UC_ARM_REG_R0, 0 if a == b else (-1 & 0xFFFFFFFF if a < b else 1))

    def _stub_strcpy(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        src = self.read_cstr(self.uc.reg_read(UC_ARM_REG_R1)).encode("utf-8") + b"\x00"
        self.uc.mem_write(dst, src)
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_strcat(self) -> None:
        dst = self.uc.reg_read(UC_ARM_REG_R0)
        cur = self.read_cstr(dst).encode("utf-8")
        add = self.read_cstr(self.uc.reg_read(UC_ARM_REG_R1)).encode("utf-8") + b"\x00"
        self.uc.mem_write(dst + len(cur), add)
        self.uc.reg_write(UC_ARM_REG_R0, dst)

    def _stub_atoi(self) -> None:
        p = self.uc.reg_read(UC_ARM_REG_R0)
        s = self.read_cstr(p).strip() if p else "0"
        val = 0
        for i, ch in enumerate(s):
            if i == 0 and ch in "+-":
                continue
            if not ch.isdigit():
                s = s[:i]
                break
        try:
            val = int(s) if s and s not in "+-" else 0
        except ValueError:
            val = 0
        self.uc.reg_write(UC_ARM_REG_R0, val & 0xFFFFFFFF)

    def _stub_read_file(self) -> None:
        fd = self.uc.reg_read(UC_ARM_REG_R0)
        buf = self.uc.reg_read(UC_ARM_REG_R1)
        cnt = self.uc.reg_read(UC_ARM_REG_R2)
        nread_ptr = self.uc.reg_read(UC_ARM_REG_R3)
        f = self.files.get(fd)
        if f is None:
            if nread_ptr:
                self.write_u32(nread_ptr, 0)
            self.uc.reg_write(UC_ARM_REG_R0, 0)
            return
        data = f.read(cnt)
        if data:
            self.uc.mem_write(buf, data)
        if nread_ptr:
            self.write_u32(nread_ptr, len(data))
        self.uc.reg_write(UC_ARM_REG_R0, 1)

    def _ret_from_dll(self, val: int) -> None:
        self.uc.reg_write(UC_ARM_REG_R0, val & 0xFFFFFFFF)
        self.uc.reg_write(UC_ARM_REG_PC, self.uc.reg_read(UC_ARM_REG_LR))

    def _dll_open_file(self, _h) -> None:
        path_ptr = self.uc.reg_read(UC_ARM_REG_R0)
        path = self.read_cstr(path_ptr)
        if not os.path.exists(path):
            print(f"[FILE_OPEN_MISS] {path}")
            self._ret_from_dll(0xFFFFFFFF)
            return
        fd = self.next_fd
        self.next_fd += 1
        self.files[fd] = open(path, "rb")
        if self.trace_ext:
            print(f"[FILE_OPEN] fd=0x{fd:x} {path}")
        self._ret_from_dll(fd)

    def _dll_close_file(self, _h) -> None:
        fd = self.uc.reg_read(UC_ARM_REG_R0)
        f = self.files.pop(fd, None)
        if f is not None:
            f.close()
        self._ret_from_dll(1)

    def _dll_get_file_size(self, _h) -> None:
        fd = self.uc.reg_read(UC_ARM_REG_R0)
        hi_ptr = self.uc.reg_read(UC_ARM_REG_R1)
        f = self.files.get(fd)
        if f is None:
            self._ret_from_dll(0xFFFFFFFF)
            return
        cur = f.tell()
        f.seek(0, os.SEEK_END)
        sz = f.tell()
        f.seek(cur, os.SEEK_SET)
        if hi_ptr:
            self.write_u32(hi_ptr, (sz >> 32) & 0xFFFFFFFF)
        self._ret_from_dll(sz & 0xFFFFFFFF)

    def _dll_seek_file(self, _h) -> None:
        file_obj = self.uc.reg_read(UC_ARM_REG_R0)
        fd = self.read_u32(file_obj)
        dist_lo = struct.unpack("<i", struct.pack("<I", self.uc.reg_read(UC_ARM_REG_R1)))[0]
        hi_ptr = self.uc.reg_read(UC_ARM_REG_R2)
        method = self.uc.reg_read(UC_ARM_REG_R3)
        f = self.files.get(fd)
        if f is None:
            self._ret_from_dll(0xFFFFFFFF)
            return
        pos = dist_lo
        if hi_ptr:
            hi = struct.unpack("<i", struct.pack("<I", self.read_u32(hi_ptr)))[0]
            pos = (hi << 32) | (dist_lo & 0xFFFFFFFF)
        whence = {0: os.SEEK_SET, 1: os.SEEK_CUR, 2: os.SEEK_END}.get(method, os.SEEK_SET)
        new_pos = f.seek(pos, whence)
        if hi_ptr:
            self.write_u32(hi_ptr, (new_pos >> 32) & 0xFFFFFFFF)
        self._ret_from_dll(new_pos & 0xFFFFFFFF)

    def _dll_read_file(self, _h) -> None:
        file_obj = self.uc.reg_read(UC_ARM_REG_R0)
        fd = self.read_u32(file_obj)
        buf = self.uc.reg_read(UC_ARM_REG_R1)
        cnt = self.uc.reg_read(UC_ARM_REG_R2)
        f = self.files.get(fd)
        if f is None:
            self._ret_from_dll(0)
            return
        data = f.read(cnt)
        if data:
            self.uc.mem_write(buf, data)
        self._ret_from_dll(1 if len(data) == cnt else 0)

    def _stub_throw(self) -> None:
        lr = self.uc.reg_read(UC_ARM_REG_LR)
        raise RuntimeError(f"Guest threw C++ exception from lr=0x{lr:08x}")

    def _on_code(self, uc: Uc, address: int, size: int, user_data) -> None:
        if address == SENTINEL_RET:
            uc.emu_stop()
            return
        handler = self.ext_handlers.get(address)
        if handler is not None:
            if self.trace_ext:
                lr = uc.reg_read(UC_ARM_REG_LR)
                print(f"[EXT] 0x{address:08x} lr=0x{lr:08x} r0=0x{uc.reg_read(UC_ARM_REG_R0):08x}")
            handler()
        else:
            if address not in self.unknown_ext_seen:
                self.unknown_ext_seen.add(address)
                lr = uc.reg_read(UC_ARM_REG_LR)
                r0 = uc.reg_read(UC_ARM_REG_R0)
                r1 = uc.reg_read(UC_ARM_REG_R1)
                iat = self.iat_info.get(address)
                print(f"[UNHANDLED_EXT] pc=0x{address:08x} iat={iat} lr=0x{lr:08x} (rva=0x{lr - DLL_BASE:08x}) r0=0x{r0:08x} r1=0x{r1:08x}")
                uc.emu_stop()

    def _on_unmapped(self, uc: Uc, access: int, address: int, size: int, value: int, user_data) -> bool:
        pc = uc.reg_read(UC_ARM_REG_PC)
        lr = uc.reg_read(UC_ARM_REG_LR)
        print(f"[UNMAPPED] access={access} addr=0x{address:08x} size={size} pc=0x{pc:08x} lr=0x{lr:08x}")
        return False

    def hook_dll(self, addr: int, fn: callable) -> None:
        self.dll_hooks[addr] = fn
        self.uc.hook_add(UC_HOOK_CODE, lambda uc, a, s, ud: fn(self), None, addr, addr)

    def call(self, func_addr: int, args: list[int] = (), max_insns: int = 50_000_000) -> int:
        self.uc.reg_write(UC_ARM_REG_CPSR, 0x10)  # ARM User mode first (before banked SP/LR)
        sp = STACK_TOP
        if len(args) > 4:
            for extra in reversed(args[4:]):
                sp -= 4
                self.write_u32(sp, extra)
        regs = [UC_ARM_REG_R0, UC_ARM_REG_R1, UC_ARM_REG_R2, UC_ARM_REG_R3]
        for i, val in enumerate(args[:4]):
            self.uc.reg_write(regs[i], val & 0xFFFFFFFF)
        self.uc.reg_write(UC_ARM_REG_SP, sp)
        self.uc.reg_write(UC_ARM_REG_LR, SENTINEL_RET)
        self.uc.emu_start(func_addr, SENTINEL_RET, count=max_insns)
        return self.uc.reg_read(UC_ARM_REG_R0)


def _decode_cell_center_e5(card_dir: str, rec_id: int) -> tuple[int, int, int, int, int]:
    """Return (lat_e5, lon_e5, fam, data_off, data_len) for a second_index record."""
    sec_path = os.path.join(card_dir, "Data", "lmore_data", "second_index.binary")
    with open(sec_path, "rb") as f:
        f.seek(rec_id * 32)
        rec = f.read(32)
    if len(rec) < 32:
        raise ValueError(f"Record {rec_id} out of range in {sec_path}")
    klo, khi, data_off, data_len = struct.unpack("<4I", rec[:16])
    fam = (khi >> 26) & 0xF
    depth = klo & 0x3F
    combined = ((khi & 0x03FFFFFF) << 32) | klo
    bound = 20_037_508
    earth_r = 6_378_137.0
    la0, la1, lo0, lo1 = -bound, bound, -bound, bound
    sh = 56
    for _ in range(depth):
        q = (combined >> sh) & 3
        ml = (la0 + la1) // 2
        mn = (lo0 + lo1) // 2
        if q & 2:
            la0 = ml
        else:
            la1 = ml
        if q & 1:
            lo0 = mn
        else:
            lo1 = mn
        sh -= 2
    lat = (math.degrees(2.0 * math.atan(math.exp(la0 / earth_r)) - math.pi / 2.0)
           + math.degrees(2.0 * math.atan(math.exp(la1 / earth_r)) - math.pi / 2.0)) / 2.0
    lon = (math.degrees(lo0 / earth_r) + math.degrees(lo1 / earth_r)) / 2.0
    return int(round(lat * 1e5)), int(round(lon * 1e5)), fam, data_off, data_len


def _check_base_node0_edges(card_dir: str, rec_id: int, data_off: int, data_len: int) -> int:
    """Return node 0's total_edges in data.binary0 for rec_id."""
    if data_len < 7:
        return 0
    d0_path = os.path.join(card_dir, "Data", "lmore_data", "data.binary0")
    with open(d0_path, "rb") as f:
        f.seek(data_off)
        hdr = f.read(min(data_len, 1024))
    cnt = hdr[0] or 256
    ca, cb = hdr[1], hdr[2]
    cc = cnt - ca - cb
    te = 4 + ca + 2 * cb + 3 * cc
    if te + 3 > len(hdr):
        return 0
    return (hdr[te + 2] >> 4) & 0xF


def main() -> int:
    ap = argparse.ArgumentParser(description="Standalone Unicorn ARM DLL harness for NavMapPluginMyGlobal.dll / .bin")
    repo_dll = os.path.join(os.path.dirname(__file__), "..", "samples", "nav-decomp", "NavMapPluginMyGlobal.dll")
    default_bin = (
        "/tmp/NavMapPluginMyGlobal_merged.bin"
        if os.path.exists("/tmp/NavMapPluginMyGlobal_merged.bin")
        else (os.path.abspath(repo_dll) if os.path.exists(repo_dll) else "/tmp/NavMapPluginMyGlobal.bin")
    )
    ap.add_argument("--bin", default=default_bin)
    ap.add_argument("--card", default="/tmp/cerf-nc/nc-card")
    ap.add_argument("--start", type=int, default=37786, help="Start Lmore record ID (default: 37786 Raleigh_DT)")
    ap.add_argument("--end", type=int, default=25984, help="End Lmore record ID (default: 25984 Durham_DT)")
    ap.add_argument("--max-insns", type=int, default=500_000_000)
    ap.add_argument("--trace-ext", action="store_true")
    args = ap.parse_args()

    s_lat_e5, s_lon_e5, s_fam, s_off, s_len = _decode_cell_center_e5(args.card, args.start)
    e_lat_e5, e_lon_e5, e_fam, e_off, e_len = _decode_cell_center_e5(args.card, args.end)
    for role, rec_id, fam, off, ln in (("start", args.start, s_fam, s_off, s_len), ("end", args.end, e_fam, e_off, e_len)):
        if fam != 0 or ln == 0:
            print(f"ERROR: {role} rec={rec_id} is not a non-empty base cell (fam={fam}, len={ln})", file=sys.stderr)
            return 2
        n0_edges = _check_base_node0_edges(args.card, rec_id, off, ln)
        if n0_edges == 0:
            print(f"ERROR: {role} rec={rec_id} node 0 has total_edges=0; choose a connected cell", file=sys.stderr)
            return 2

    h = DllChHarness(args.bin, args.card, trace_ext=args.trace_ext)
    h.ext_handlers[0x400F9000] = lambda: h.uc.reg_write(UC_ARM_REG_R0, 1)
    h.ext_handlers[0x400F9010] = lambda: (h.uc.reg_write(UC_ARM_REG_R0, 0), h.uc.reg_write(UC_ARM_REG_R1, 0))
    lmore_obj = h.malloc(0x4000)
    h.uc.mem_write(lmore_obj, b"\x00" * 0x4000)
    lmore_path = os.path.join(args.card, "Data", "lmore_data") + "/"
    path_str = h.alloc_cstr(lmore_path)
    print(f"Harness initialized: bin={args.bin}, lmore_obj=0x{lmore_obj:08x}, path={lmore_path!r}")
    lmore_open_addr = (DLL_BASE + 0x003A8288) if h.is_pe else 0x44258288
    lmore_global_ptr = (DLL_BASE + 0x00943FF0) if h.is_pe else 0x447F3FF0
    ch_ctor_addr = (DLL_BASE + 0x003D02A4) if h.is_pe else 0x442802A4
    ch_expand_addr = (DLL_BASE + 0x003D1CA4) if h.is_pe else 0x44281CA4
    ch_route_addr = (DLL_BASE + 0x003D41D4) if h.is_pe else 0x442841D4

    if h.is_pe:
        h.call(DLL_BASE + 0x003A19DC, [], max_insns=5_000_000)
        h.call(DLL_BASE + 0x003A858C, [], max_insns=5_000_000)
    rc = h.call(lmore_open_addr, [lmore_obj, path_str], max_insns=50_000_000)
    pc = h.uc.reg_read(UC_ARM_REG_PC)
    print(f"LmoreMap::Ctor+Open returned rc=0x{rc:08x} pc=0x{pc:08x} files={len(h.files)} unknown_ext={len(h.unknown_ext_seen)}")
    if rc == 0 or pc != SENTINEL_RET:
        return 1
    h.write_u32(lmore_global_ptr, lmore_obj)

    lmore_holder = h.malloc(4)
    h.write_u32(lmore_holder, lmore_obj)
    router_obj = h.malloc(0x4000)
    h.uc.mem_write(router_obj, b"\x00" * 0x4000)
    ch = router_obj + 8
    if h.is_pe:
        router_ctor_addr = DLL_BASE + 0x003A969C
        h.call(router_ctor_addr, [router_obj, lmore_holder], max_insns=50_000_000)
        h.write_u32(ch + 0x4F0, 100000)
    else:
        h.write_u32(router_obj + 0, lmore_holder)
        h.write_u32(ch + 0, lmore_holder)
        h.write_u32(ch + 224 + 4, 0x3F000000)
        h.write_u32(ch + 600 + 4, 0x3F000000)
        h.uc.mem_write(ch + 204 + 57, b"\x01")
        h.uc.mem_write(ch + 580 + 57, b"\x01")
        h.call(ch_ctor_addr, [ch], max_insns=50_000_000)
    h.write_u32(ch + 0x510, 0x400F9000)
    h.write_u32(ch + 0x51C, 0x400F9010)

    c1 = h.malloc(96)
    h.uc.mem_write(c1, b"\x00" * 96)
    h.write_u32(c1 + 0, args.start)
    h.write_u32(c1 + 8, args.start)
    h.write_u32(c1 + 0x4C, s_lon_e5 & 0xFFFFFFFF)
    h.write_u32(c1 + 0x50, s_lat_e5 & 0xFFFFFFFF)

    c2 = h.malloc(96)
    h.uc.mem_write(c2, b"\x00" * 96)
    h.write_u32(c2 + 0, args.end)
    h.write_u32(c2 + 8, args.end)
    h.write_u32(c2 + 0x4C, e_lon_e5 & 0xFFFFFFFF)
    h.write_u32(c2 + 0x50, e_lat_e5 & 0xFFFFFFFF)

    pops = [0] * 6
    fwd_pops = [0] * 6
    bwd_pops = [0] * 6
    climbs = [0] * 6
    prunes = [0] * 6

    def on_expand(uc, a, s, u):
        r0 = uc.reg_read(UC_ARM_REG_R0)
        r1 = uc.reg_read(UC_ARM_REG_R1)
        if h.is_pe:
            nd = h.read_u32(r0 + 0x38)
            lvl = (h.read_u32(nd + 0x14) & 0xFFFF) if nd else -1
            is_bwd = h.read_u32(r0 + 0x4)
        else:
            lvl = int.from_bytes(bytes(uc.mem_read(r0 + 32, 4)), "little", signed=True)
            is_bwd = h.read_u32(r1 + 0x5C)
        if 0 <= lvl < 6:
            pops[lvl] += 1
            if is_bwd:
                bwd_pops[lvl] += 1
            else:
                fwd_pops[lvl] += 1

    def on_climb(uc, a, s, u):
        lvl = uc.reg_read(UC_ARM_REG_R0)
        if 0 <= lvl < 6:
            climbs[lvl] += 1

    def on_prune(uc, a, s, u):
        lvl = uc.reg_read(UC_ARM_REG_R8)
        if 0 <= lvl < 6:
            prunes[lvl] += 1

    h.uc.hook_add(UC_HOOK_CODE, on_expand, None, ch_expand_addr, ch_expand_addr)
    h.uc.hook_add(
        UC_HOOK_CODE,
        lambda uc, a, s, u: uc.reg_write(UC_ARM_REG_R1, 0) if uc.reg_read(UC_ARM_REG_R1) >= 1 else None,
        None,
        DLL_BASE + 0x003AEE3C if h.is_pe else 0x4425EE3C,
        DLL_BASE + 0x003AEE3C if h.is_pe else 0x4425EE3C,
    )
    h.uc.hook_add(
        UC_HOOK_CODE,
        lambda uc, a, s, u: uc.reg_write(UC_ARM_REG_R1, 0) if uc.reg_read(UC_ARM_REG_R1) >= 1 else None,
        None,
        DLL_BASE + 0x003AEE50 if h.is_pe else 0x4425EE50,
        DLL_BASE + 0x003AEE50 if h.is_pe else 0x4425EE50,
    )
    if not h.is_pe:
        h.uc.hook_add(UC_HOOK_CODE, on_climb, None, 0x44283888, 0x44283888)
        h.uc.hook_add(UC_HOOK_CODE, on_prune, None, 0x44283978, 0x44283978)

    r_rc = h.call(ch_route_addr, [ch, c1, 1, c2, 1, 0], max_insns=args.max_insns)
    r_pc = h.uc.reg_read(UC_ARM_REG_PC)
    best = struct.unpack("<d", bytes(h.uc.mem_read(ch + 0x48, 8)))[0]
    print(
        f"route_ch({args.start} -> {args.end}) rc=0x{r_rc:08x} pc=0x{r_pc:08x} best={best:.1f} "
        f"pops={tuple(pops)} fwd_pops={tuple(fwd_pops)} bwd_pops={tuple(bwd_pops)} "
        f"climbs={tuple(climbs)} prunes={tuple(prunes)} unknown_ext={len(h.unknown_ext_seen)}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
