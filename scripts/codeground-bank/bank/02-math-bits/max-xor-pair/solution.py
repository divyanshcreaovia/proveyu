def solve(nums):
    # decide the answer bit by bit from the top: can some pair reach best | bit, given the prefixes?
    best, mask = 0, 0
    for b in range(30, -1, -1):
        mask |= 1 << b
        prefixes = {x & mask for x in nums}
        cand = best | (1 << b)
        for p in prefixes:
            if cand ^ p in prefixes:
                best = cand
                break
    return best
