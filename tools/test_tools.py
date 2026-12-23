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
        self.assertEqual(15, len(list(matrix.combinations())))
