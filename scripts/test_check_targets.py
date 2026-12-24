#!/usr/bin/env python3
"""Tests for check_targets.py. Run: python3 scripts/test_check_targets.py"""
import unittest

import check_targets as ct

APPS = {"app": "com.app"}


def table(cell, anchor="app"):
    return ("| App | What's removed | Version to patch | Updated |\n"
            "|---|---|---|---|\n"
            "| [App](#%s) | Ads on `9.9` | %s | 1/1/26 |\n" % (anchor, cell))


def check(cell, targets, anchor="app"):
    return ct.compare(ct.readme_rows(table(cell, anchor)),
                      {"com.app": targets}, APPS)


class Readme(unittest.TestCase):
    def test_suffix_marks_one_version(self):
        self.assertEqual(ct.parse_versions("`2.0` ⚠️ experimental · `1.0`"),
                         {"2.0": True, "1.0": False})

    def test_colon_marks_all_that_follow(self):
        self.assertEqual(
            ct.parse_versions("[`1`](u) · ⚠️ experimental: [`2`](u) · `3` (TV)"),
            {"1": False, "2": True, "3": True})

    def test_only_the_version_column_is_read(self):
        self.assertEqual(ct.readme_rows(table("`1.0`")),
                         [(3, "app", {"1.0": False})])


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
        self.assertEqual(check("`1.0`", {"1.0": False}), ([], []))

    def test_listed_but_not_targeted(self):
        problems, _ = check("`2.0`", {"1.0": False})
        self.assertIn("2.0 is not a target", problems[0])

    def test_flag_disagreement_both_ways(self):
        for cell, in_code in (("`1.0`", True), ("`1.0` ⚠️ experimental", False)):
            problems, _ = check(cell, {"1.0": in_code})
            self.assertEqual(len(problems), 1, cell)

    def test_unlisted_fallback_is_quiet_and_experimental_is_a_note(self):
        problems, notes = check("`2.0`", {"3.0": True, "2.0": False, "1.0": False})
        self.assertEqual(problems, [])
        self.assertEqual(len(notes), 1)
        self.assertIn("3.0", notes[0])

    def test_unknown_app_and_missing_row(self):
        problems, _ = check("`1.0`", {"1.0": False}, anchor="new")
        self.assertEqual(len(problems), 2)

    def test_missing_table(self):
        self.assertTrue(ct.compare([], {}, APPS)[0])


if __name__ == "__main__":
    unittest.main()
