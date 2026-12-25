#!/usr/bin/env python3
"""Tests for check_targets.py. Run: python3 scripts/test_check_targets.py"""
import unittest

import check_targets as ct

APPS = {"app": "com.app"}


HEAD = "# Title\n\n## 📊 Patch status\n\n"


def table(cell, anchor="app"):
    return (HEAD + "| App | Status | Recommended build | Coverage | Updated |\n"
            "|:---|:---:|:---|:---|:---:|\n"
            "| **[App](#%s)** | 🟢 | %s | Ads on `9.9` | 1/1/26 |\n"
            "\n## Install\n\n| [Other](#other) | <kbd>5.0</kbd> |\n"
            % (anchor, cell))


def card(version, small, anchor="app"):
    return (HEAD + '<table>\n  <tr>\n    <td align="center">\n'
            '      <a href="#%s"><b>App</b></a><br>\n'
            '      <sub>All ads</sub><br>\n'
            '      <a href="https://e.com/x"><kbd>%s</kbd></a>\n'
            '      <sub>%s</sub>\n    </td>\n  </tr>\n</table>\n'
            % (anchor, version, small))


def compare(text, targets):
    return ct.compare(ct.readme_rows(text), {"com.app": targets}, APPS)


def check(cell, targets, anchor="app"):
    return compare(table(cell, anchor), targets)


class Readme(unittest.TestCase):
    def test_warning_marks_one_version(self):
        self.assertEqual(
            ct.parse_versions('<a href="u"><kbd>2.0</kbd></a> ⚠️ · '
                              '<kbd>1.0</kbd> (TV) | ⚠️ note'),
            {"2.0": True, "1.0": False})

    def test_table_row_outside_the_section_is_ignored(self):
        self.assertEqual(ct.readme_rows(table("<kbd>1.0</kbd>")),
                         [(7, "app", {"1.0": False})])

    def test_card(self):
        small = '<a href="#app">2.0 exp →</a> · 1/1/26'
        self.assertEqual(ct.readme_rows(card("1.0", small)),
                         [(8, "app", {"1.0": False})])
        self.assertEqual(ct.readme_rows(card("1.0", "⚠️ exp · 1/1/26")),
                         [(8, "app", {"1.0": True})])


class Resolve(unittest.TestCase):
    def test_short_forms(self):
        targets = ["6.23.23+v15.5-armv7a", "13.0.1 build 25028", "1.0.1"]
        for short, full in (("6.23.23", targets[0]), ("13.0.1 (25028)", targets[1]),
                            ("1.0.1 (101)", targets[2]), ("1.0.1", targets[2])):
            self.assertEqual(ct.resolve(short, targets), [full], short)

    def test_not_a_partial_number_or_wrong_build(self):
        self.assertEqual(ct.resolve("1.0", ["1.0.1"]), [])
        self.assertEqual(ct.resolve("1.0.1 (2)", ["1.0.1 build 3"]), [])

    def test_ambiguous(self):
        problems, _ = check("<kbd>1.0</kbd>", {"1.0+a": False, "1.0+b": False})
        self.assertIn("could mean", problems[0])


class Kotlin(unittest.TestCase):
    def parse(self, source):
        problems = []
        return ct.parse_targets(source, "x.kt", problems), problems

    def test_forms_and_comments(self):
        got, problems = self.parse('''
            Compatibility(
                packageName = "com.app",
                // AppTarget("0.1") was dropped
                targets = listOf(
                    AppTarget("3.0 (beta)", isExperimental = true), // see "x"
                    AppTarget(version = "2.0", isExperimental = false),
                    AppTarget("1.0", 101, isExperimental = true,
                              description = "Get it at https://e.com (big)"),
                ),
            )''')
        self.assertEqual(problems, [])
        self.assertEqual(got, [("com.app", "3.0 (beta)", True),
                               ("com.app", "2.0", False),
                               ("com.app", "1.0", True)])

    def test_unreadable_target_is_reported(self):
        _, problems = self.parse(
            'Compatibility(packageName = "com.app", '
            'targets = listOf(AppTarget(LATEST)))')
        self.assertEqual(len(problems), 1)


class Compare(unittest.TestCase):
    def test_match(self):
        self.assertEqual(check("<kbd>1.0</kbd>", {"1.0": False}), ([], []))

    def test_listed_but_not_targeted(self):
        problems, _ = check("<kbd>2.0</kbd>", {"1.0": False})
        self.assertIn("2.0 is not a target", problems[0])

    def test_flag_disagreement_both_ways(self):
        for cell, in_code in (("<kbd>1.0</kbd>", True), ("<kbd>1.0</kbd> ⚠️", False)):
            problems, _ = check(cell, {"1.0": in_code})
            self.assertEqual(len(problems), 1, cell)

    def test_unlisted_fallback_is_quiet_and_experimental_is_a_note(self):
        problems, notes = check("<kbd>2.0</kbd>", {"3.0": True, "2.0": False, "1.0": False})
        self.assertEqual(problems, [])
        self.assertEqual(len(notes), 1)
        self.assertIn("3.0", notes[0])

    def test_unknown_app_and_missing_row(self):
        problems, _ = check("<kbd>1.0</kbd>", {"1.0": False}, anchor="new")
        self.assertEqual(len(problems), 2)

    def test_missing_table(self):
        self.assertTrue(ct.compare([], {}, APPS)[0])


if __name__ == "__main__":
    unittest.main()
