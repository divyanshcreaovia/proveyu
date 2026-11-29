def solve(s):
    out = []
    parts = []

    def go(i):
        if len(parts) == 4:
            if i == len(s):
                out.append(".".join(parts))
            return
        left = 4 - len(parts)
        if len(s) - i < left or len(s) - i > 3 * left:
            return
        for ln in (1, 2, 3):
            if i + ln > len(s):
                break
            p = s[i:i + ln]
            if (ln > 1 and p[0] == "0") or int(p) > 255:
                break
            parts.append(p)
            go(i + ln)
            parts.pop()

    go(0)
    return out    # shorter parts first == lexicographic, since '.' sorts before every digit
