def solve(stalls, k):
    a = sorted(stalls)

    def fits(d):
        count, last = 1, a[0]
        for x in a:
            if x - last >= d:
                count += 1
                last = x
                if count >= k:
                    return True
        return count >= k

    lo, hi = 1, (a[-1] - a[0]) // (k - 1)
    while lo < hi:
        mid = (lo + hi + 1) // 2
        if fits(mid):
            lo = mid
        else:
            hi = mid - 1
    return lo
