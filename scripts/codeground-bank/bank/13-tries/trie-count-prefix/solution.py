def solve(ops):
    # node: [children dict, words passing through, words ending here]
    root = [{}, 0, 0]
    out = []
    for t in ops:
        kind, w = t[0], t[2:]
        if kind == "i" or kind == "d":
            step = 1 if kind == "i" else -1
            node = root
            for c in w:
                nxt = node[0].get(c)
                if nxt is None:
                    nxt = node[0][c] = [{}, 0, 0]
                node = nxt
                node[1] += step
            node[2] += step
            continue
        node = root
        for c in w:
            node = node[0].get(c)
            if node is None:
                break
        if node is None:
            out.append(0)
        else:
            out.append(node[2] if kind == "e" else node[1])
    return out
