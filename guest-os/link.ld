ENTRY(_start)
SECTIONS {
  . = 0x40200000;
  .text : { KEEP(*(.text.boot)) *(.text*) }
  .rodata : { *(.rodata*) }
  .data : { *(.data*) }
  .bss (NOLOAD) : ALIGN(16) {
    __bss_start = .;
    *(.bss*) *(COMMON)
    . = ALIGN(16);
    __bss_end = .;
  }
  .stack (NOLOAD) : ALIGN(16) { . += 65536; stack_top = .; }
  /DISCARD/ : { *(.comment*) *(.note*) *(.eh_frame*) }
}
