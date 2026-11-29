def solve(nums, target):
    a = sorted(nums)
    n = len(a)
    later = [set(a[k:]) for k in range(n + 1)]        # values at positions >= k
    found = set()
    for i in range(n):
        for j in range(i + 1, n):
            for k in range(j + 1, n):
                d = target - a[i] - a[j] - a[k]
                if d in later[k + 1]:
                    found.add((a[i], a[j], a[k], d))
    return [list(q) for q in sorted(found)]
