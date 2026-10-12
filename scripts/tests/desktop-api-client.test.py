"""Credential destination tests; no application process or production credentials."""
import importlib.util
from pathlib import Path
import tempfile
import json
import unittest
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

if __name__ == "__main__": unittest.main()
