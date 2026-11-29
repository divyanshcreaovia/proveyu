from collections import OrderedDict


def solve(ops):
    cap = ops[0][0]
    cache = OrderedDict()
    out = []
    for op in ops[1:]:
        key = op[1]
        if op[0] == 1:
            if key in cache:
                cache.move_to_end(key)
            elif len(cache) == cap:
                cache.popitem(last=False)
            cache[key] = op[2]
        elif key in cache:
            cache.move_to_end(key)
            out.append(cache[key])
        else:
            out.append(-1)
    return out
