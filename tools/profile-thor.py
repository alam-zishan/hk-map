#!/usr/bin/env python3
"""Read-only CPU, memory, GPU and presentation sampling on the AYN Thor."""
import argparse
import json
import os
import re
import shlex
import statistics
import subprocess
import sys

EDEN = 'dev.eden.eden_emulator'
KGSL = '/sys/class/kgsl/kgsl-3d0'


def processes(ps, package, eden=EDEN):
    names = {eden: 'eden', package: 'atlas', 'hk-map-relay': 'relay',
             'hk-map-journal': 'journal', 'surfaceflinger': 'compositor'}
    rows = [line.split(None, 2) for line in ps.splitlines()[1:] if line.strip()]
    result = {}
    for pid, _, name in rows:
        if name in names:
            if names[name] in result:
                raise ValueError('multiple processes for ' + name)
            result[names[name]] = int(pid)
    for pid, parent, name in rows:
        if int(parent) == result.get('relay'):
            result['relay_' + name + '_' + pid] = int(pid)
    if 'eden' not in result:
        raise ValueError('Eden is not running')
    return result


def memory(dump):
    totals = re.search(r'TOTAL PSS:\s*(\d+)\s+TOTAL RSS:\s*(\d+)', dump)
    if not totals:
        raise ValueError('missing dumpsys meminfo totals')
    return dict(pss=int(totals[1]), rss=int(totals[2]),
                graphics=int(re.search(r'Graphics:\s*(\d+)', dump)[1]))


def sample_script(pids, layers, seconds, gpu=True):
    # One ADB shell. Keep samples closer than the 128-frame compositor history.
    commands = ['set -e', 'i=0', f'while [ "$i" -le {seconds} ]; do',
                'echo SAMPLE', 'cat /proc/uptime',
                'cat ' + ' '.join(f'/proc/{pid}/stat' for pid in pids.values()),
                f'cat {KGSL}/gpubusy {KGSL}/gpuclk' if gpu else 'echo unavailable']
    for layer, name in layers.items():
        commands += ['echo ' + layer, 'dumpsys SurfaceFlinger --latency ' + shlex.quote(name)]
    commands += ['i=$((i+1))', f'if [ "$i" -le {seconds} ]; then sleep 1; fi', 'done']
    return '\n'.join(commands)


def decode(raw, pids, layers):
    samples = []
    frames = {name: set() for name in layers}
    for block in raw.split('SAMPLE\n')[1:]:
        lines = iter(block.splitlines())
        t = float(next(lines).split()[0])
        cpu = {}
        for name, pid in pids.items():
            row = next(lines)
            if not row.startswith(str(pid) + ' ('):
                raise ValueError('process changed during run')
            fields = row.rsplit(')', 1)[1].split()
            cpu[name] = int(fields[11]) + int(fields[12])  # utime + stime
        reading = next(lines)
        if reading == 'unavailable':
            busy = total = clock = None
        else:
            busy, total = map(int, reading.split())
            clock = int(next(lines))
        layer = None
        for row in lines:
            if row in frames:
                layer = row
            elif layer and len(row.split()) == 3:
                stamp = int(row.split()[1])
                if 0 < stamp < 2**63 - 1:
                    frames[layer].add(stamp)
        samples.append((t, cpu, busy, total, clock))
    return samples, frames


def summarize(samples, frames, hz, mem):
    start, first = samples[0][:2]
    end, last = samples[-1][:2]
    duration = end - start
    if duration <= .1 or hz <= 0:
        raise ValueError('invalid elapsed time or clock rate')
    gpu = any(s[3] is not None for s in samples[1:])
    if gpu and any(total is None or total <= 0 or not 0 <= busy <= total
                   for _, _, busy, total, _ in samples[1:]):
        raise ValueError('GPU counter inactive or invalid. Check both displays and resume Eden.')
    cpu = {p: (last[p] - ticks) * 100 / hz / duration for p, ticks in first.items()}
    measured = [p for p in cpu if p != 'compositor']
    helpers = [p for p in measured if p not in ('eden', 'atlas')]
    report = {}
    for name, group in [('combined', measured), ('helpers', helpers)] + [(p, [p]) for p in cpu]:
        report[name] = dict(cpu_pct=round(sum(cpu[p] for p in group), 2),
                            pss_mib=round(sum(mem[p]['pss'] for p in group) / 1024, 2))
        if name in mem:
            report[name]['graphics_mib'] = round(mem[name]['graphics'] / 1024, 2)
            report[name]['rss_mib'] = round(mem[name]['rss'] / 1024, 2)
    for name, times in frames.items():
        # Exclude stale frames and the most recent presentation still in flight.
        window = duration - 0.1
        stamps = sorted(t for t in times if start * 1e9 <= t < (end - .1) * 1e9)
        report[name]['present_hz'] = round(len(stamps) / window, 2)
        if len(stamps) > 1:
            gaps = sorted(b-a for a, b in zip(stamps, stamps[1:]))
            report[name]['p95_interval_ms'] = round(gaps[int(.95 * (len(gaps)-1))] / 1e6, 2)
    readings = samples[1:]
    report['device'] = dict(seconds=round(duration, 2),
                            gpu_busy_pct=round(100 * sum(s[2] for s in readings) /
                                               sum(s[3] for s in readings), 2) if gpu else None,
                            gpu_mean_mhz=round(statistics.mean(s[4] for s in readings) / 1e6, 2) if gpu else None)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('-s', '--serial', default=os.environ.get('SERIAL') or os.environ.get('ANDROID_SERIAL'))
    parser.add_argument('--seconds', type=int, default=30)
    parser.add_argument('--package', default='dev.hkmap.atlas')
    parser.add_argument('--eden-package', default=os.environ.get('EDEN_PACKAGE', EDEN))
    parser.add_argument('--no-gpu', action='store_true', help='Skip Adreno counters')
    args = parser.parse_args()
    if not args.serial or args.seconds < 2:
        parser.error('set SERIAL and sample for at least 2 seconds')

    def shell(command):
        return subprocess.check_output(['adb', '-s', args.serial, 'shell', command], text=True)

    pids = processes(shell('ps -A -o PID,PPID,NAME'), args.package, args.eden_package)
    layers = {}
    for name in shell('dumpsys SurfaceFlinger --list').splitlines():
        if name.startswith('SurfaceView[' + args.eden_package + '/') and '(BLAST)#' in name:
            layers['eden'] = name
        elif name.startswith('HK Map#') and 'atlas' in pids:
            layers['atlas'] = name
    if 'eden' not in layers:
        raise ValueError('no active Eden surface. Check that the game is open.')
    hz = int(shell('getconf CLK_TCK'))
    print('Sampling ' + ', '.join(pids) + ' ...', file=sys.stderr, flush=True)
    gpu = not args.no_gpu and shell(
        f'if [ -r {KGSL}/gpubusy ] && [ -r {KGSL}/gpuclk ]; then echo yes; fi').strip() == 'yes'
    raw = shell(sample_script(pids, layers, args.seconds, gpu))
    samples, frames = decode(raw, pids, layers)
    if len(samples) != args.seconds + 1:
        raise ValueError('incomplete measurements')
    if not frames['eden']:
        raise ValueError('no game presentation data. Check whether Eden is paused.')
    mem = {p: memory(shell(f'dumpsys meminfo {pid}')) for p, pid in pids.items()}
    print(json.dumps(summarize(samples, frames, hz, mem), indent=2))


if __name__ == '__main__':
    main()
