def solve(nums, k):
    count = {0: 1}
    x = total = 0
    for v in nums:
        x ^= v
        total += count.get(x ^ k, 0)
        count[x] = count.get(x, 0) + 1
    return total
