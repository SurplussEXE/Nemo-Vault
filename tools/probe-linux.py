"""Reproducible protocol-only smoke test; never reads the user's real profile."""
import json, os, pathlib, selectors, subprocess, tempfile

def run():
    with tempfile.TemporaryDirectory(prefix="nemo-vault-probe-") as home:
        env = {"PATH": os.environ["PATH"], "LANG": "C.UTF-8", "HOME": home,
               "CODEX_HOME": home, "TMPDIR": home}
        with open(pathlib.Path(home) / "stderr", "w") as err:
            p = subprocess.Popen(["codex", "app-server", "--listen", "stdio://"],
                                 cwd=home, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                 stderr=err)
            selector = selectors.DefaultSelector()
            selector.register(p.stdout, selectors.EVENT_READ)
            buffer = bytearray()
            def send(obj):
                p.stdin.write(json.dumps(obj).encode()+b"\n")
                p.stdin.flush()
            def receive(id):
                for _ in range(128):
                    while b"\n" not in buffer:
                        if not selector.select(15): raise TimeoutError("response timeout")
                        chunk=os.read(p.stdout.fileno(),65536)
                        if not chunk: raise EOFError("engine exited")
                        buffer.extend(chunk)
                        if len(buffer)>1024*1024: raise ValueError("response too large")
                    index=buffer.index(b"\n")
                    response=json.loads(buffer[:index])
                    del buffer[:index+1]
                    if response.get("id")==id: return response["result"]
                raise ValueError("missing response")
            try:
                send({"id":1,"method":"initialize","params":{"clientInfo":{"name":"nemo_vault_probe","version":"0.1.0"}}})
                init=receive(1)
                send({"method":"initialized"})
                send({"id":2,"method":"account/read","params":{"refreshToken":False}})
                account=receive(2)
                assert account["account"] is None and account["requiresOpenaiAuth"] is True
                print("PASS: initialize and clean account/read:",init.get("platformOs"),init.get("platformFamily"))
                p.stdin.close()
                assert p.wait(timeout=10)==0
            finally:
                selector.close()
                if p.poll() is None:
                    p.kill()
                    p.wait()
                p.stdout.close()
if __name__=="__main__": run()
