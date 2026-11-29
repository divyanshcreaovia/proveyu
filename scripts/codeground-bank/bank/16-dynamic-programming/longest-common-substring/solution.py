def solve(a, b):
    # binary search on the length: a common substring of length L exists, then also of every shorter length
    def common(length):
        seen = {a[i:i + length] for i in range(len(a) - length + 1)}
        return any(b[j:j + length] in seen for j in range(len(b) - length + 1))

    lo, hi = 0, min(len(a), len(b))
    while lo < hi:
        mid = (lo + hi + 1) // 2
        if common(mid):
            lo = mid
        else:
            hi = mid - 1
    return lo
