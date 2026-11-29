def solve(n, k):
    out = []
    cur = []

    def go(start):
        if len(cur) == k:
            out.append(cur[:])
            return
        for x in range(start, n - (k - len(cur)) + 2):   # leave room for the numbers still to pick
            cur.append(x)
            go(x + 1)
            cur.pop()

    go(1)
    return out
