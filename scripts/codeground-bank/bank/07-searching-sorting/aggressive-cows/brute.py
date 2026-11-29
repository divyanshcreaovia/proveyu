from itertools import combinations


def solve(stalls, k):
    a = sorted(stalls)
    if len(a) <= 12:
        return max(min(c[i + 1] - c[i] for i in range(k - 1)) for c in combinations(a, k))
    # larger inputs: the answer is a distance between two stalls; try them from the largest down
    for d in sorted({y - x for i, x in enumerate(a) for y in a[i + 1:]}, reverse=True):
        count, last = 1, a[0]
        for x in a[1:]:
            if x - last >= d:
                count, last = count + 1, x
        if count >= k:
            return d
