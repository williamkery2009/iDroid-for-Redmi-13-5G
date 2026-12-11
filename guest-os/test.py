import subprocess, selectors, time, sys
p=subprocess.Popen(["qemu-system-aarch64","-M","virt","-cpu","cortex-a53","-m","128M","-nographic","-monitor","none","-kernel","out/aether.elf"],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
sel=selectors.DefaultSelector()
sel.register(p.stdout,selectors.EVENT_READ)
def expect(token):
    data=b""
    end=time.monotonic()+15
    while time.monotonic()<end:
        if sel.select(max(0,end-time.monotonic())):
            chunk=p.stdout.read1(4096)
            if not chunk:break
            data+=chunk
            if token in data:
                print(data.decode(errors="replace"),end="")
                return
    raise RuntimeError("Missing "+repr(token)+": "+repr(data))
try:
    expect(b"aether> ")
    p.stdin.write(b"write test hello-kernel\r");p.stdin.flush()
    expect(b"aether> ")
    p.stdin.write(b"cat test\r");p.stdin.flush()
    expect(b"hello-kernel\r\n")
    p.stdin.write(b"mem\r");p.stdin.flush()
    expect(b" / 65536 bytes")
    print("\nBOOT AND RAM FILE TEST PASSED")
finally:
    p.terminate()
    try:p.wait(timeout=3)
    except subprocess.TimeoutExpired:p.kill();p.wait()
