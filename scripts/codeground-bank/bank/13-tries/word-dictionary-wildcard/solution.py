def solve(ops):
    root = {}
    out = []
    for t in ops:
        w = t[2:]
        if t[0] == "a":
            node = root
            for c in w:
                node = node.setdefault(c, {})
            node["$"] = True
            continue
        level = [root]  # all trie nodes that match the pattern so far
        for c in w:
            nxt = []
            for node in level:
                if c == ".":
                    nxt.extend(v for k, v in node.items() if k != "$")
                elif c in node:
                    nxt.append(node[c])
            level = nxt
            if not level:
                break
        out.append("true" if any("$" in node for node in level) else "false")
    return out
