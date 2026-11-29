def solve(nums, k):
    total = 0
    for i in range(len(nums)):
        x = 0
        for j in range(i, len(nums)):
            x ^= nums[j]
            if x == k:
                total += 1
    return total
