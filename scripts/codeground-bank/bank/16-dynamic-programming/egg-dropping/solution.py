def solve(eggs, floors):
    # cover[e] = the most floors that m drops and e eggs can settle; one more drop: cover[e] += cover[e - 1] + 1
    cover = [0] * (eggs + 1)
    m = 0
    while cover[eggs] < floors:
        m += 1
        for e in range(eggs, 0, -1):
            cover[e] += cover[e - 1] + 1
    return m
