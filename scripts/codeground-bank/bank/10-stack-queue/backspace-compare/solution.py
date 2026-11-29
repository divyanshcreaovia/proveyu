def solve(s, t):
    def typed(x):
        out = []
        for c in x:
            if c == "#":
                if out:
                    out.pop()
            else:
                out.append(c)
        return out

    return typed(s) == typed(t)
