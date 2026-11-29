def solve(ops):
    cap = ops[0][0]
    items = []          # [key, value], least recently used first
    out = []
    for op in ops[1:]:
        found = [it for it in items if it[0] == op[1]]
        if op[0] == 1:
            if found:
                items.remove(found[0])
            elif len(items) == cap:
                items.pop(0)
            items.append([op[1], op[2]])
        elif found:
            items.remove(found[0])
            items.append(found[0])
            out.append(found[0][1])
        else:
            out.append(-1)
    return out
