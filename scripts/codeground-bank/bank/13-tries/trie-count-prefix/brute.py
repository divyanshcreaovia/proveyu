def solve(ops):
    stored, out = [], []
    for t in ops:
        w = t[2:]
        if t[0] == "i":
            stored.append(w)
        elif t[0] == "d":
            stored.remove(w)
        elif t[0] == "e":
            out.append(stored.count(w))
        else:
            out.append(sum(1 for x in stored if x.startswith(w)))
    return out
