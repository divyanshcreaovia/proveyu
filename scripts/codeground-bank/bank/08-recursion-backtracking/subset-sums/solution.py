def solve(nums):
    sums = [0]
    for x in nums:
        sums += [s + x for s in sums]
    sums.sort()
    return sums
