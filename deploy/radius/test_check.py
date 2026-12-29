import subprocess
import unittest
from unittest.mock import patch
from check import decide

MAC = "02-AB-12-34-56-CD"


class Trial(unittest.TestCase):
    @patch("check.subprocess.run")
    def test_binding(self, run):
        for user, mac in [("other", MAC), ("hugo-test", ""), ("hugo-test", "AA-BB-CC-DD-EE-99")]:
            self.assertIsNone(decide(user, mac))
        run.assert_not_called()

    @patch("check.subprocess.run")
    def test_expiry(self, run):
        for output, expected in [("120\n", 120), ("59", 59), ("0", None), ("-1", None),
                                 ("", None), ("30\n60", None), ("bad", None)]:
            run.return_value.stdout = output
            self.assertEqual(decide("hugo-test", MAC), expected)
            self.assertIn("mac=02:AB:12:34:56:CD", run.call_args.args[0])

    @patch("check.subprocess.run", side_effect=subprocess.TimeoutExpired("psql", 3))
    def test_db_down(self, run):
        self.assertIsNone(decide("hugo-test", MAC))
