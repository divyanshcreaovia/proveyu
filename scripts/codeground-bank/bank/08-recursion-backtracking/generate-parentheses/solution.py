def solve(n):
    out = []

    def go(cur, opened, closed):
        if len(cur) == 2 * n:
            out.append("".join(cur))
            return
        if opened < n:
            cur.append("(")
            go(cur, opened + 1, closed)
            cur.pop()
        if closed < opened:
            cur.append(")")
            go(cur, opened, closed + 1)
            cur.pop()

    go([], 0, 0)
    return out
