def solve(nums, target):
    sums = [0]  # the sum of every subset
    for x in nums:
        sums += [s + x for s in sums]
    return sums.count(target)
