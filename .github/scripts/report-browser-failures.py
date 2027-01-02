"""Turns the failed tests of a Playwright run into GitHub annotations.

The same idea as report-test-failures.py, for the JSON report of Playwright. Usage:
    report-browser-failures.py "<objective title>"
"""

import json
import re
import sys
from pathlib import Path

MAX_MESSAGE = 600


def escape(text, is_property=False):
    text = text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    return text.replace(":", "%3A").replace(",", "%2C") if is_property else text


def specs(suite):
    yield from suite.get("specs", [])
    for child in suite.get("suites", []):
        yield from specs(child)


def main():
    objective = sys.argv[1]
    report = Path("test-results/report.json")
    if not report.exists():
        return
    for suite in json.loads(report.read_text()).get("suites", []):
        for spec in specs(suite):
            if spec["ok"]:
                continue
            errors = [e for test in spec["tests"] for result in test["results"] for e in result.get("errors", [])]
            message = re.sub(r"\x1b\[[0-9;]*m", "", errors[0].get("message", "") if errors else "")
            message = message.split("Call log:")[0].strip()[:MAX_MESSAGE]
            print(f"::error title={escape(f'{objective} | ' + spec['title'], is_property=True)}::{escape(message) or 'Sin mensaje'}")


if __name__ == "__main__":
    main()
