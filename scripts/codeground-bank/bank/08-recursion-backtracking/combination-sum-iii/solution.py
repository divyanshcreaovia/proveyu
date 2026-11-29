def solve(k, n):
    out, cur = [], []

    def go(start, remain):
        if len(cur) == k:
            if remain == 0:
                out.append(cur[:])
            return
        for d in range(start, 10):
            if d > remain:
                break
            cur.append(d)
            go(d + 1, remain - d)
            cur.pop()

    go(1, n)
    return out
