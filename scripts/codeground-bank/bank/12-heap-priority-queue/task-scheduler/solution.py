from collections import Counter


def solve(tasks, n):
    counts = Counter(tasks).values()
    top = max(counts)
    with_top = sum(1 for c in counts if c == top)
    return max(len(tasks), (top - 1) * (n + 1) + with_top)
