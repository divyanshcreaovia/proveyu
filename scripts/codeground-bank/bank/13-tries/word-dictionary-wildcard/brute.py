def solve(ops):
    words, out = [], []
    for t in ops:
        w = t[2:]
        if t[0] == "a":
            words.append(w)
        else:
            ok = any(len(x) == len(w) and all(p == "." or p == c for p, c in zip(w, x)) for x in words)
            out.append("true" if ok else "false")
    return out
