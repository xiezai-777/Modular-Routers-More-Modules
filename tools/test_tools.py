import tempfile
import unittest
from pathlib import Path

import benchmark
import matrix


class ToolsTest(unittest.TestCase):
    def test_p95_and_zero(self):
        self.assertEqual(95, benchmark.p95(range(1, 101)))
        self.assertEqual(19, benchmark.p95(range(1, 21)))
        self.assertEqual([1, ""], benchmark.diff(0, 1))
        self.assertEqual([-1, 50], benchmark.diff(2, 1))

    def test_synthetic_only(self):
        with tempfile.TemporaryDirectory() as folder:
            p = Path(folder) / "ticks.csv"
            p.write_text("version,load\n")
            with self.assertRaisesRegex(ValueError, "missing"):
                benchmark.aggregate(p)
            p.write_text("version,routers,load,adaptive,run,tick,mspt,wall_ms,delivered,heap_mib,gc_ms\n"
                         "synthetic,100,full,on,1,1,2,50,5,50,1\n")
            with self.assertRaisesRegex(ValueError, "need runs"):
                benchmark.aggregate(p, 0)
            with p.open("a") as out:
                out.write("synthetic,100,full,on,2,1,9,50,5,50,1\nsynthetic,100,full,on,3,1,4,50,5,50,1\n")
            _, summary = benchmark.aggregate(p, 0)
            self.assertEqual([4, 4, 20, 100, 50, 1], next(iter(summary.values())))
            with self.assertRaisesRegex(ValueError, "incomplete"):
                benchmark.aggregate(p)

    def test_matrix_requires_transitive_deps(self):
        index = {"ars_nouveau": {"required": [{"modId": "curios"}, {"modId": "geckolib"}]},
                 "curios": {"required": []}}
        mods, missing = matrix.resolve(index, {"ars_nouveau"}, "client")
        self.assertIn("curios", mods)
        self.assertEqual(["geckolib"], missing)
        groups = {name: (client, server) for name, client, server in matrix.combinations()}
        self.assertEqual(({"jei"}, {"jei"}), groups["only-jei"])
        self.assertIn("jei", groups["full"][0])
        self.assertNotIn("jei", groups["minus-jei"][1])

    def test_pause_overlap_and_wakeups(self):
        from join_ticks import combine
        with tempfile.TemporaryDirectory() as folder:
            d = Path(folder)
            (d / "gc.log").write_text("[100ms][info][gc] GC(2) Pause Young (Normal) 2M->1M(5M) 12.500ms\n")
            (d / "probe.csv").write_text("version,routers,load,adaptive,run,tick,mspt,wall_ms,delivered,heap_mib,uptime_ms\n"
                                         "synthetic,0,empty,off,1,2,5,50,0,50,93\n"
                                         "synthetic,0,empty,off,1,3,5,50,0,50,143\n")
            self.assertEqual([5.5, 7], [r["gc_ms"] for r in combine(d)])
            p = d / "wake.csv"
            p.write_text("version,routers,adaptive,trial,supply_tick,first_delivery_tick\n" +
                         "".join(f"synthetic,100,on,{i},100,{100+i}\n" for i in range(1, 21)))
            self.assertEqual((20, 10.5, 19, 20), benchmark.wakeups(p)[0][3:])
