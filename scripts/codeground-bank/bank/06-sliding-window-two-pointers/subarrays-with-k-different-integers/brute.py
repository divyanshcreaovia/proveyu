def solve(nums, k):
    n = len(nums)
    count = 0
    for i in range(n):
        seen = set()
        for j in range(i, n):
            seen.add(nums[j])
            if len(seen) == k:
                count += 1
    return count
