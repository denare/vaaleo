"""Exercise the packaged gateway on loopback, without real providers or persistent user data."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
import urllib.error
import urllib.request

jar = Path("backend/target/gateway-0.1.jar").resolve()
with tempfile.TemporaryDirectory() as temp:
    state = Path(temp) / "quota.json"
    for attempt in range(2):
        with open(Path(temp) / "process.log", "w") as log:
            proc = subprocess.Popen(
                ["java", "-jar", str(jar), "--server.address=127.0.0.1", "--server.port=0"],
                env={"PATH": os.environ["PATH"], "QUOTA_STATE_PATH": str(state)},
                cwd=temp, stdout=log, stderr=subprocess.STDOUT)
            try:
                import re
                for _ in range(240):
                    assert proc.poll() is None, "gateway exited at startup"
                    match = re.search(r"Tomcat started on port (\d+)", Path(log.name).read_text())
                    if match:
                        break
                    time.sleep(.25)
                assert match, "gateway failed to start"
                url = "http://127.0.0.1:" + match[1]
                with urllib.request.urlopen(url + "/health", timeout=5) as result:
                    assert json.load(result) == dict(status="up", ai="none", weather=False, durableQuota=True)
                for route, body, status in [("/session", b"start", 503), ("/weather", b"Arusha", 503),
                                             ("/intent", b"shoes", 401)]:
                    req = urllib.request.Request(url + route, body, {"Content-Type": "text/plain"})
                    try:
                        urllib.request.urlopen(req, timeout=5)
                        raise AssertionError(route)
                    except urllib.error.HTTPError as err:
                        failure = json.load(err)
                        assert err.code == failure["error"] == status and set(failure) == {"trace", "error"}, route
                assert sum(json.loads(state.read_text())["ipUsage"].values()) == (attempt+1)*2
            finally:
                proc.terminate()
                assert proc.wait(timeout=25) in (0, 143)
                assert "Graceful shutdown complete" in Path(log.name).read_text()
print("Loopback health, disabled providers, redacted errors, persistent counters and shutdown passed")
