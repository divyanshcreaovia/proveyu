def solve(nums, x):
    for i, v in enumerate(nums):
        if v == x:
            return i
    return -1
