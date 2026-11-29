def solve(s):
    out = []
    for i, c in enumerate(s):
        if i == 0 or s[i - 1] == " ":
            out.append(c.upper())
        else:
            out.append(c.lower())
    return "".join(out)
