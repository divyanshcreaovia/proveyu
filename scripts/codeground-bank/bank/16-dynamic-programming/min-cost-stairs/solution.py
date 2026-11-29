def solve(cost):
    a, b = 0, 0  # cheapest way to stand on the step two below / one below the current one, before paying it
    for c in cost:
        a, b = b, min(a, b) + c
    return min(a, b)
