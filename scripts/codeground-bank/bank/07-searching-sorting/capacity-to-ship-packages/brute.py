def solve(weights, days):
    cap = max(weights)
    while True:
        count, load = 1, 0
        for w in weights:
            if load + w > cap:
                count, load = count + 1, 0
            load += w
        if count <= days:
            return cap
        cap += 1
