def solve(citations):
    n = len(citations)
    count = [0] * (n + 1)
    for c in citations:
        count[min(c, n)] += 1
    have = 0
    for h in range(n, -1, -1):
        have += count[h]
        if have >= h:
            return h
    return 0
