def solve(nums, target):
    n = len(nums)
    if n <= 14:
        return any(sum(nums[i] for i in range(n) if m >> i & 1) == target for m in range(1 << n))
    sums = {0}
    for x in nums:
        sums = sums | {s + x for s in sums}
    return target in sums
