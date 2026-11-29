def solve(weights, values, capacity):
    # every reachable total weight with the best value for it, adding one item at a time
    best = {0: 0}
    for w, v in zip(weights, values):
        nxt = dict(best)
        for tw, tv in best.items():
            if tw + w <= capacity and nxt.get(tw + w, -1) < tv + v:
                nxt[tw + w] = tv + v
        best = nxt
    return max(best.values())
