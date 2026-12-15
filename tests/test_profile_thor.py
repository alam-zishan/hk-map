"""Offline fixtures for the AYN Thor ADB profiler."""
import runpy
import unittest
from pathlib import Path

profiler = runpy.run_path(str(Path(__file__).resolve().parents[1] / 'tools/profile-thor.py'))


class ProfileThorTest(unittest.TestCase):
    def test_process_groups(self):
        ps = """PID PPID NAME
1 0 init
2 1 dev.eden.eden_emulator
3 1 dev.hkmap.atlas
4 1 hk-map-relay
5 4 logcat
6 1 logcat
7 1 surfaceflinger
8 1 unrelated name with spaces
"""
        pids = profiler['processes'](ps, 'dev.hkmap.atlas')
        self.assertEqual(pids, dict(eden=2, atlas=3, relay=4, relay_logcat_5=5, compositor=7))
        self.assertEqual(profiler['memory'](' Graphics: 8192  8200\n TOTAL PSS: 10240  TOTAL RSS: 40000'),
                         dict(graphics=8192, pss=10240, rss=40000))

    def test_timing(self):
        def block(second, ticks, gpu, timestamp):
            return (f'SAMPLE\n{second} 0\n42 (a process) S ' + '0 ' * 10 +
                    f'{ticks} 8 0 0\n{gpu}\n401000000\neden\n16666666\n'
                    '0 0 0\n1 9223372036854775807 3\n1 9010000000 3\n'
                    f'1 10100000000 3\n1 {timestamp} 3\n')

        raw = (block(10, 100, '1 10', 9000000000) + block(11, 130, '30 100', 10500000000)
               + block(12, 140, '120 200', 11990000000))
        samples, frames = profiler['decode'](raw, {'eden': 42}, ['eden'])
        result = profiler['summarize'](samples, frames, 100,
                                       {'eden': dict(graphics=0, pss=1024, rss=2048)})
        self.assertEqual(result['eden']['present_hz'], 1.05)  # two unique in-window frames
        self.assertEqual(result['eden']['cpu_pct'], 20)
        self.assertEqual(result['device']['gpu_busy_pct'], 50)
        self.assertEqual(result['combined']['pss_mib'], 1)

    def test_alternate_eden_and_no_gpu(self):
        pids = profiler['processes']('PID PPID NAME\n42 1 dev.eden.test', 'dev.hkmap.atlas', 'dev.eden.test')
        self.assertEqual(pids, {'eden': 42})
        self.assertNotIn('kgsl', profiler['sample_script'](pids, {}, 2, False))
        raw = ''.join(f'SAMPLE\n{t} 0\n42 (eden) S ' + '0 ' * 10 +
                      f'{t} 0\nunavailable\n' for t in (1, 2, 3))
        samples, frames = profiler['decode'](raw, pids, {})
        report = profiler['summarize'](samples, frames, 100,
                                       {'eden': dict(graphics=0, pss=1024, rss=2048)})
        self.assertIsNone(report['device']['gpu_busy_pct'])
        self.assertIsNone(report['device']['gpu_mean_mhz'])
        self.assertEqual(report['eden']['cpu_pct'], 1)

    def test_sleep(self):
        with self.assertRaisesRegex(ValueError, 'GPU counter'):
            profiler['summarize']([(10, {}, 0, 0, 0), (11, {}, 0, 0, 0)], {}, 100, {})


if __name__ == '__main__':
    unittest.main()
