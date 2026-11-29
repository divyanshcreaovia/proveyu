def solve(s):
    # distinct substrings = all substrings - common prefixes of neighbouring suffixes in sorted order
    n = len(s)
    sa = sorted(range(n), key=lambda i: s[i:])
    rank = [0] * n
    for r, i in enumerate(sa):
        rank[i] = r
    lcp_sum, k = 0, 0  # Kasai's algorithm
    for i in range(n):
        if rank[i] == 0:
            k = 0
            continue
        j = sa[rank[i] - 1]
        while i + k < n and j + k < n and s[i + k] == s[j + k]:
            k += 1
        lcp_sum += k
        if k:
            k -= 1
    return n * (n + 1) // 2 - lcp_sum
