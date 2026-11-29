def solve(nums, goal):
    n = len(nums)
    count = 0
    for i in range(n):
        s = 0
        for j in range(i, n):
            s += nums[j]
            if s == goal:
                count += 1
    return count
