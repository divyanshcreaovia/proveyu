def solve(nums):
    n = len(nums)
    res = [-1] * n
    stack = []
    for k in range(2 * n):
        x = nums[k % n]
        while stack and nums[stack[-1]] < x:
            res[stack.pop()] = x
        if k < n:
            stack.append(k)
    return res
