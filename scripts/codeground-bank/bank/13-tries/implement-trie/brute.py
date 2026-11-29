def solve(ops):
    words, out = [], []
    for t in ops:
        w = t[2:]
        if t[0] == "i":
            words.append(w)
        elif t[0] == "s":
            out.append("true" if w in words else "false")
        else:
            out.append("true" if any(x.startswith(w) for x in words) else "false")
    return out
