def solve(nums):
    n = len(nums)
    total = 0
    for b in range(31):
        c = 0
        for x in nums:
            c += (x >> b) & 1
        total += c * (n - c)
    return total
