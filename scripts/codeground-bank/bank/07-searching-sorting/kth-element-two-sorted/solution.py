def solve(a, b, k):
    if len(a) > len(b):
        a, b = b, a
    m, n = len(a), len(b)
    inf = float("inf")
    lo, hi = max(0, k - n), min(k, m)  # how many of the k smallest come from a
    while True:
        i = (lo + hi) // 2
        j = k - i
        a_left = a[i - 1] if i > 0 else -inf
        a_right = a[i] if i < m else inf
        b_left = b[j - 1] if j > 0 else -inf
        b_right = b[j] if j < n else inf
        if a_left > b_right:
            hi = i - 1
        elif b_left > a_right:
            lo = i + 1
        else:
            return max(a_left, b_left)
