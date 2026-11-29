def digits_upto(x):
    # total digits written for 1..x
    total, lo, d = 0, 1, 1
    while lo <= x:
        hi = min(x, lo * 10 - 1)
        total += (hi - lo + 1) * d
        lo *= 10
        d += 1
    return total


def solve(n):
    lo, hi = 1, n  # the smallest x with digits_upto(x) >= n holds the n-th digit
    while lo < hi:
        mid = (lo + hi) // 2
        if digits_upto(mid) >= n:
            hi = mid
        else:
            lo = mid + 1
    s = str(lo)
    return int(s[n - digits_upto(lo - 1) - 1])
