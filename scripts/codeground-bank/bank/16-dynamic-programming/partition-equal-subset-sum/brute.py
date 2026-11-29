def solve(nums):
    n, total = len(nums), sum(nums)
    if n <= 14:
        return any(2 * sum(nums[i] for i in range(n) if m >> i & 1) == total for m in range(1 << n))
    sums = {0}
    for x in nums:
        sums = sums | {s + x for s in sums}
    return any(2 * s == total for s in sums)
