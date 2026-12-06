# SPDX-License-Identifier: GPL-3.0-only
"""Negative and positive tests; all mutations confined to copies and temporary files."""
import copy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("generator", Path(__file__).with_name("generate-rgb-preview.py"))
g = importlib.util.module_from_spec(spec)
spec.loader.exec_module(g)

class GeneratorTests(unittest.TestCase):
    def setUp(self):
        self.data = g.load(g.SOURCE.read_text(encoding="utf-8"))

    def reject(self, mutate):
        d = copy.deepcopy(self.data)
        mutate(d)
        with self.assertRaises(ValueError):
            g.render(d)

    def test_exact_deterministic(self):
        self.assertEqual(g.render(self.data), g.render(copy.deepcopy(self.data)))
        self.assertEqual(g.check_projection(g.SOURCE, g.TARGET), 51)

    def test_invalid_json(self):
        with self.assertRaises(ValueError):
            g.load('{"profiles":')

    def test_duplicate_json_key(self):
        with self.assertRaises(ValueError):
            g.load('{"schema":1,"schema":1}')

    def test_duplicate_id(self):
        self.reject(lambda d: d["profiles"][1].update(id=d["profiles"][0]["id"]))

    def test_invalid_enum(self):
        for k in ("geometry", "evidence"):
            with self.subTest(k=k):
                self.reject(lambda d: d["profiles"][0].update({k:"UNKNOWN"}))

    def test_wait_geometry(self):
        self.reject(lambda d: next(r for r in d["profiles"] if r["evidence"] == "WAIT_RGB").update(geometry="LOGO"))

    def test_wait_identity(self):
        def mutate(d):
            w = next(r for r in d["profiles"] if r["evidence"] == "WAIT_RGB")
            w["evidence"] = "RGB_DOCUMENTED"
            d["profiles"][0].update(evidence="WAIT_RGB", geometry="GENERIC")
        self.reject(mutate)

    def test_invalid_count(self):
        self.reject(lambda d: d["profiles"].pop())

    def test_bad_schema(self):
        self.reject(lambda d: d.update(schema=True))

    def test_bad_source_hash(self):
        self.reject(lambda d: d.update(sourceResearchSha256="0"*64))

    def test_extra_fields(self):
        self.reject(lambda d: d["profiles"][0].update(physicalLocked=False))

    def test_malformed_id(self):
        self.reject(lambda d: d["profiles"][0].update(id="not an id"))

    def test_bad_string(self):
        self.reject(lambda d: d["profiles"][0].update(label=" "))
        self.reject(lambda d: d["profiles"][0].update(productCode=123))

    def test_wrong_container(self):
        self.reject(lambda d: d.update(profiles="wrong"))

    def test_generated_drift(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / "Generated.kt"
            target.write_bytes(g.render(self.data).encode("utf-8"))
            self.assertEqual(g.check_projection(g.SOURCE, target), 51)
            target.write_bytes(target.read_bytes()+b" ")
            with self.assertRaisesRegex(ValueError, "drift"):
                g.check_projection(g.SOURCE, target)

    def test_nonstandard_json_constants(self):
        for literal in ("NaN", "Infinity", "-Infinity"):
            with self.subTest(literal=literal), self.assertRaises(ValueError):
                g.load('{"scope":' + literal + '}')

    def test_nubia_research_only(self):
        rows = {r["id"]:r for r in self.data["profiles"]}
        for key, code in (("nubia-neo-3-5g","Z2464N"),("nubia-neo-3-gt-5g","Z2465N")):
            self.assertEqual(rows[key]["productCode"], code)
            self.assertEqual(rows[key]["geometry"], "STRIP_RGB" if key == "nubia-neo-3-5g" else "DIGITS_03")
            self.assertEqual(rows[key]["evidence"], "RGB_DOCUMENTED")

    def test_new_geometry_assignments(self):
        rows = {r["id"]:r for r in self.data["profiles"]}
        self.assertEqual(rows["poco-f4-gt"]["geometry"], "X_RGB")
        self.assertEqual(rows["asus-rog-phone-3"]["geometry"], "LOGO")
        self.assertEqual(rows["asus-rog-phone-3-strix-edition"]["geometry"], "LOGO")
        self.assertNotIn("nubia-neo-3-gt-5g-free-fire", rows)

    def test_wait_cannot_use_new_geometry(self):
        for shape in ("X_RGB", "STRIP_RGB", "DIGITS_03", "MECHA_LOOP", "FOUR_STRIPS", "EAGLE_EYE", "EAGLE_EYE_FAN", "FAN_LOGO_X", "CROSSHAIR_STRIPS", "HALO_FAN_TRIGGERS", "FLASH_RING", "FRAME_FAN_LOGO_TRIGGERS", "FAN_RING"):
            with self.subTest(shape=shape):
                self.reject(lambda d: next(r for r in d["profiles"] if r["evidence"] == "WAIT_RGB").update(geometry=shape))

    def test_mecha_and_neo5_profiles(self):
        rows = {r["id"]:r for r in self.data["profiles"]}
        self.assertEqual(rows["infinix-gt-20-pro"]["geometry"], "MECHA_LOOP")
        self.assertEqual(rows["infinix-gt-30-pro"]["geometry"], "FOUR_STRIPS")
        self.assertEqual(rows["infinix-gt-30-pro"]["productCode"], "X6873")
        self.assertEqual(rows["redmagic-9-pro"]["geometry"], "GAMING")
        for key, code in (("nubia-neo-5-5g","Z2571N"),("nubia-neo-5-gt","Z2570N")):
            self.assertEqual(rows[key]["productCode"], code)
            self.assertEqual(rows[key]["geometry"], "EAGLE_EYE" if key == "nubia-neo-5-5g" else "EAGLE_EYE_FAN")

    def test_neo5_geometry_inventory(self):
        rows = self.data["profiles"]
        self.assertEqual(len(rows), 51)
        self.assertEqual(sum(r["geometry"] == "GENERIC" for r in rows), 13)
        self.assertEqual(len({r["geometry"] for r in rows}), 19)

    def test_redmagic10_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        p = rows["redmagic-10-pro"]
        self.assertEqual(p["geometry"], "FAN_LOGO_X")
        self.assertEqual(p["label"], "REDMAGIC 10 Pro (not Japan)")
        self.assertEqual(p["evidence"], "RGB_DOCUMENTED")
        self.assertIsNone(p["productCode"])
        self.assertNotIn("redmagic-10-pro-japan", rows)
        self.assertEqual(rows["redmagic-8-pro"]["geometry"], "GENERIC")
        self.assertEqual(sum(r["geometry"] == "FAN_LOGO_X" for r in rows.values()), 1)

    def test_gt50_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        p = rows["infinix-gt-50-pro"]
        self.assertEqual(p["geometry"], "CROSSHAIR_STRIPS")
        self.assertEqual(p["productCode"], "X6891")
        self.assertEqual(p["evidence"], "RGB_DOCUMENTED")
        self.assertEqual(sum(r["productCode"] is not None for r in rows.values()), 20)
        self.assertEqual(sum(r["geometry"] == "CROSSHAIR_STRIPS" for r in rows.values()), 1)
        self.assertNotIn("infinix-gt-50-pro-unknown", rows)
        self.assertEqual(rows["infinix-gt-30-pro"]["geometry"], "FOUR_STRIPS")

    def test_redmagic12_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        p = rows["redmagic-12-pro"]
        self.assertEqual(p["geometry"], "HALO_FAN_TRIGGERS")
        self.assertEqual(p["evidence"], "RGB_DOCUMENTED")
        self.assertIsNone(p["productCode"])
        self.assertEqual(sum(r["geometry"] == "HALO_FAN_TRIGGERS" for r in rows.values()), 1)
        self.assertEqual(rows["redmagic-10-air"]["geometry"], "FLASH_RING")
        self.assertEqual(rows["redmagic-11-air"]["geometry"], "GENERIC")
        self.assertNotIn("redmagic-12-pro-unknown", rows)

    def test_redmagic10_air_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        p = rows["redmagic-10-air"]
        self.assertEqual(p["geometry"], "FLASH_RING")
        self.assertEqual(p["evidence"], "RGB_DOCUMENTED")
        self.assertIsNone(p["productCode"])
        self.assertEqual(sum(r["geometry"] == "FLASH_RING" for r in rows.values()), 1)
        self.assertEqual(rows["redmagic-11-air"]["geometry"], "GENERIC")
        self.assertEqual(rows["redmagic-10-pro"]["geometry"], "FAN_LOGO_X")
        self.assertNotIn("redmagic-10-air-unknown", rows)

    def test_redmagic11_pro_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        p = rows["redmagic-11-pro"]
        self.assertEqual(p["geometry"], "FRAME_FAN_LOGO_TRIGGERS")
        self.assertEqual(p["evidence"], "RGB_DOCUMENTED")
        self.assertIsNone(p["productCode"])
        self.assertEqual(sum(r["geometry"] == "FRAME_FAN_LOGO_TRIGGERS" for r in rows.values()), 2)
        self.assertEqual(rows["redmagic-11-air"]["geometry"], "GENERIC")
        self.assertEqual(rows["redmagic-10s-pro"]["geometry"], "FAN_RING")
        self.assertEqual(rows["redmagic-11s-pro"]["geometry"], "FRAME_FAN_LOGO_TRIGGERS")
        self.assertNotIn("redmagic-11-pro-unknown", rows)

    def test_redmagic_s_research_only(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        for key, shape in (("redmagic-10s-pro", "FAN_RING"), ("redmagic-11s-pro", "FRAME_FAN_LOGO_TRIGGERS")):
            self.assertEqual(rows[key]["geometry"], shape)
            self.assertEqual(rows[key]["evidence"], "RGB_DOCUMENTED")
            self.assertIsNone(rows[key]["productCode"])
            self.assertNotIn(key+"-unknown", rows)
        self.assertEqual(sum(r["geometry"] == "FAN_RING" for r in rows.values()), 1)
        self.assertEqual(rows["redmagic-9-pro"]["geometry"], "GAMING")
        self.assertEqual(rows["redmagic-11-air"]["geometry"], "GENERIC")

    def test_reused_9s_and_duel2_motifs(self):
        rows = {r["id"]: r for r in self.data["profiles"]}
        for key, shape, code in (("redmagic-9s-pro", "GAMING", None), ("lenovo-legion-phone-duel-2", "LOGO", "L70081")):
            self.assertEqual(rows[key]["geometry"], shape)
            self.assertEqual(rows[key]["productCode"], code)
            self.assertEqual(rows[key]["evidence"], "RGB_DOCUMENTED")
            self.assertNotIn(key+"-unknown", rows)
        self.assertEqual(rows["redmagic-9-pro"]["geometry"], "GAMING")
        self.assertEqual(rows["lenovo-legion-phone-duel"]["geometry"], "LOGO")
        self.assertEqual(rows["redmagic-11-air"]["geometry"], "GENERIC")
        self.assertEqual(rows["tecno-pova-5-pro-5g"]["geometry"], "GENERIC")

if __name__ == "__main__":
    unittest.main(verbosity=2)
