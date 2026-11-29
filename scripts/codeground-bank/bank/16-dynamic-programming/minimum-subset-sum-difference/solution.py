def solve(nums):
    total = sum(nums)
    reach = 1  # bit s set: some subset sums to s
    for x in nums:
        reach |= reach << x
    s = total // 2
    while not reach >> s & 1:
        s -= 1
    return total - 2 * s
