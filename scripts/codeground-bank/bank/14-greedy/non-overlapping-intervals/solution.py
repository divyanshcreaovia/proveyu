def solve(intervals):
    intervals = sorted(intervals, key=lambda r: r[1])
    kept = 0
    last = -10**18
    for s, e in intervals:
        if s >= last:
            kept += 1
            last = e
    return len(intervals) - kept
