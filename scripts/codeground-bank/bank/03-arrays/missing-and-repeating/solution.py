def solve(nums):
    n = len(nums)
    d1 = sum(nums) - n * (n + 1) // 2                                   # rep - miss
    d2 = sum(x * x for x in nums) - n * (n + 1) * (2 * n + 1) // 6      # rep^2 - miss^2
    s = d2 // d1                                                         # rep + miss
    rep = (d1 + s) // 2
    return [rep, rep - d1]
