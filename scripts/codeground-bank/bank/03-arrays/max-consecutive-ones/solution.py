def solve(nums):
    best = run = 0
    for x in nums:
        run = run + 1 if x == 1 else 0
        if run > best:
            best = run
    return best
