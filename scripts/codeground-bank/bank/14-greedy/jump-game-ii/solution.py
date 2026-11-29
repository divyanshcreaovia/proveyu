def solve(nums):
    n = len(nums)
    jumps = 0
    end = far = 0
    for i in range(n - 1):
        if i + nums[i] > far:
            far = i + nums[i]
        if i == end:
            jumps += 1
            end = far
            if end >= n - 1:
                break
    return jumps
