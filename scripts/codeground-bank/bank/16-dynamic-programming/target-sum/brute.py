def solve(nums, target):
    totals = [0]  # the total of every sign choice
    for x in nums:
        totals = [t + x for t in totals] + [t - x for t in totals]
    return totals.count(target)
