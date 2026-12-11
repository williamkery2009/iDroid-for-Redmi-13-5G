CC = aarch64-linux-gnu-gcc
LD = aarch64-linux-gnu-ld
CFLAGS = -O2 -Wall -Wextra -Werror -ffreestanding -fno-stack-protector -fno-pic -fno-pie -mgeneral-regs-only -march=armv8-a
all: out/aether.elf
out:
	mkdir -p out
out/boot.o: boot.S | out
	$(CC) $(CFLAGS) -c $< -o $@
out/kernel.o: kernel.c | out
	$(CC) $(CFLAGS) -c $< -o $@
out/aether.elf: out/boot.o out/kernel.o link.ld
	$(LD) -T link.ld -o $@ out/boot.o out/kernel.o
run: all
	qemu-system-aarch64 -M virt -cpu cortex-a53 -m 128M -nographic -monitor none -kernel out/aether.elf
clean:
	rm -rf out
.PHONY: all run clean
