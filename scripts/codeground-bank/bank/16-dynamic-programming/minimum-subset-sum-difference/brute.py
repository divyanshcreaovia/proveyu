def solve(nums):
    n, total = len(nums), sum(nums)
    if n <= 14:
        return min(abs(total - 2 * sum(nums[i] for i in range(n) if m >> i & 1)) for m in range(1 << n))
    sums = {0}
    for x in nums:
        sums = sums | {s + x for s in sums}
    return min(abs(total - 2 * s) for s in sums)
