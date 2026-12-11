import subprocess, selectors, time, re

p = subprocess.Popen(
    ["qemu-system-aarch64", "-M", "virt", "-cpu", "cortex-a53",
     "-m", "128M", "-nographic", "-monitor", "none", "-kernel", "out/aether.elf"],
    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
sel = selectors.DefaultSelector()
sel.register(p.stdout, selectors.EVENT_READ)
pending = b""

def prompt():
    global pending
    token = b"aether> "
    deadline = time.monotonic() + 15
    while token not in pending:
        left = deadline - time.monotonic()
        if left <= 0 or not sel.select(left):
            raise RuntimeError("Prompt timeout: " + repr(pending))
        chunk = p.stdout.read1(4096)
        if not chunk:
            raise RuntimeError("Guest terminated: " + repr(pending))
        pending += chunk
    response, pending = pending.split(token, 1)
    print(response.decode(errors="replace"), end="")
    return response

def command(cmd, expected=None):
    p.stdin.write(cmd.encode() + b"\r")
    p.stdin.flush()
    response = prompt()
    if expected is not None and expected not in response:
        raise AssertionError((cmd, expected, response))
    return response

try:
    assert b"AETHER_BOOT_OK" in prompt()
    command("write test hello-kernel", b"saved in RAM")
    command("cat test", b"hello-kernel\r\n")
    command("rm test", b"removed")
    command("cat test", b"not found")
    command("mem", b" / 65536 bytes")
    command("pages", b"28672 / 28672")
    command("pagetest", b"PAGE_TEST_OK")
    command("pages", b"28672 / 28672")
    command("spawn 20", b"task 1 started")
    time.sleep(.25)
    response = command("ps", b"ID  RUNS")
    match = re.search(rb"\r\n1   ([0-9]+)\r\n", response)
    assert match and int(match[1]) > 0, response
    command("kill 1", b"task stopped")
    assert b"\r\n1   " not in command("ps")
    print("\nBOOT, FILESYSTEM, PAGE ALLOCATOR AND TASK DISPATCH TESTS PASSED")
finally:
    sel.close()
    p.terminate()
    try:
        p.wait(timeout=3)
    except subprocess.TimeoutExpired:
        p.kill()
        p.wait()
