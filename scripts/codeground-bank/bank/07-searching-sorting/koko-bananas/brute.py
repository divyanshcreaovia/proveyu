def solve(piles, h):
    # Each hour eats at most k bananas, so k >= ceil(total / h). Try every speed from there upward.
    k = max(1, (sum(piles) + h - 1) // h)
    while sum((p + k - 1) // k for p in piles) > h:
        k += 1
    return k
