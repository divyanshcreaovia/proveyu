def solve(nums, k):
    count = [0] * k
    count[0] = 1
    s = total = 0
    for v in nums:
        s = (s + v) % k
        total += count[s]
        count[s] += 1
    return total
