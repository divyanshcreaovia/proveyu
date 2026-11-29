def solve(nums, k):
    count = {0: 1}
    s = total = 0
    for v in nums:
        s += v
        total += count.get(s - k, 0)
        count[s] = count.get(s, 0) + 1
    return total
