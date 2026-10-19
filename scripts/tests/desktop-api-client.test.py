"""Credential destination tests; no application process or production credentials."""
import importlib.util
from pathlib import Path
import tempfile
import json
import unittest
import sys
import io
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("desktop_api", Path(__file__).parents[1] / "desktop-api.py")
api = importlib.util.module_from_spec(spec)
spec.loader.exec_module(api)

class DestinationTests(unittest.TestCase):
    def test_untrusted_descriptor_rejected_before_decrypt_or_network(self):
        with tempfile.TemporaryDirectory(prefix="linkos-api-client-") as root:
            for address in ["https://127.0.0.1:12", "http://localhost:12", "http://127.0.0.1:12@attacker", "http://127.0.0.1:65536", "http://127.0.0.1:12/path"]:
                Path(root,"local-api.json").write_text(json.dumps({"version":1,"pid":1,"base_url":address,"token_dpapi":"unused"}),"utf-8")
                with patch.object(api,"unprotect", side_effect=AssertionError("Must not decrypt")), patch.object(api.urllib.request,"build_opener", side_effect=AssertionError("Must not connect")):
                    with self.assertRaises(ValueError): api.call(root,"GET","/v1/status")

    def test_redirect_never_forwards_credentials(self):
        self.assertIsNone(api.NoRedirect().redirect_request(None,None,307,"redirect",{},"http://attacker"))

    def test_audio_cli_preserves_exact_request_and_does_not_retry(self):
        for method, path, body in [
            ("GET", "/v1/audio/status", None), ("GET", "/v1/audio/devices", None),
            ("PUT", "/v1/audio/configuration", {"playback":"", "capture":"render-id"}),
            ("PUT", "/v1/audio/volume", {"value":70}),
            ("POST", "/v1/audio/stop", {"id":"000102030405060708090a0b0c0d0e0f"}),
            ("POST", "/v1/files/open", {"device":"a"*64,"id":"b"*32}),
            ("POST", "/v1/files/folder", {}),
            ("POST", "/v1/peripherals/photo-preview", {"id":"b"*32}),
        ]:
            args=["desktop-api.py","--state-dir","isolated","--method",method,"--path",path]
            if body is not None: args += ["--json",json.dumps(body)]
            with patch.object(sys,"argv",args), patch.object(api,"call",return_value={}) as call, patch.object(sys,"stdout",io.StringIO()):
                api.main()
                call.assert_called_once_with("isolated",method,path,body)

if __name__ == "__main__": unittest.main()
