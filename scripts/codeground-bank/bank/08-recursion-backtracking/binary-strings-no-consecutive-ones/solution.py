def solve(n):
    out = []

    def go(cur):
        if len(cur) == n:
            out.append("".join(cur))
            return
        cur.append("0")
        go(cur)
        cur.pop()
        if not cur or cur[-1] != "1":
            cur.append("1")
            go(cur)
            cur.pop()

    go([])
    return out
