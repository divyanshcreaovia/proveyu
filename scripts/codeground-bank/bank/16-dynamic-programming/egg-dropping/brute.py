def solve(eggs, floors):
    # the classic table: drops[e][f] = 1 + min over the first floor x of the worse outcome (breaks / survives)
    k = min(eggs, floors)
    drops = [[f for f in range(floors + 1)] for _ in range(k + 1)]  # one egg: f drops
    for e in range(2, k + 1):
        for f in range(1, floors + 1):
            drops[e][f] = 1 + min(max(drops[e - 1][x - 1], drops[e][f - x]) for x in range(1, f + 1))
    return drops[k][floors]
