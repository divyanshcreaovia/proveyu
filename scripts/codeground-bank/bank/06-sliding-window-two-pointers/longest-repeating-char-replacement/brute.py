def solve(s, k):
    n = len(s)
    best = 0
    for i in range(n):
        cnt = {}
        for j in range(i, n):
            cnt[s[j]] = cnt.get(s[j], 0) + 1
            if (j - i + 1) - max(cnt.values()) <= k:
                best = max(best, j - i + 1)
    return best
