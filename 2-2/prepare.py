"""Puts together the folder that is checked: prepare.py <learner's compensations> <original compensations> <new folder>

The program is the original, with its inherited faults fixed: the tests of the learner have to pass with it.
From the learner come only the tests, the agreement and what the tests need.
"""
import json
import shutil
import sys
from pathlib import Path

learner, original, out = (Path(path) for path in sys.argv[1:4])
SKIP = shutil.ignore_patterns("node_modules", "target", "dist", ".angular", "test-results", "playwright")


def tests_of(root):
    """What the learner writes, relative to the folder."""
    yield from (file for file in (root / "api/src/test").rglob("*") if file.is_file())
    yield from (file for file in (root / "contract").rglob("*") if file.is_file())
    yield from (file for file in (root / "e2e/tests").rglob("*") if file.is_file())
    # Specs, and helpers that do not exist in the original
    yield from (file for file in (root / "web/src").rglob("*") if file.is_file()
                and (file.name.endswith(".spec.ts") or not (original / file.relative_to(root)).exists()))


shutil.copytree(original, out, ignore=SKIP)
for file in list(tests_of(out)):
    file.unlink()
for file in tests_of(learner):
    target = out / file.relative_to(learner)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(file, target)
for name, planted, right in json.loads((Path(__file__).parent / "inherited.json").read_text()):
    text = (out / name).read_text()
    assert text.count(planted) == 1, name
    (out / name).write_text(text.replace(planted, right))
