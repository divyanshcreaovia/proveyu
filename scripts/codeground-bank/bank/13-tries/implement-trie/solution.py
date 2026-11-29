def solve(ops):
    root = {}
    out = []
    for t in ops:
        kind, w = t[0], t[2:]
        if kind == "i":
            node = root
            for c in w:
                node = node.setdefault(c, {})
            node["$"] = True
            continue
        node = root
        for c in w:
            node = node.get(c)
            if node is None:
                break
        found = node is not None and (kind == "p" or "$" in node)
        out.append("true" if found else "false")
    return out
