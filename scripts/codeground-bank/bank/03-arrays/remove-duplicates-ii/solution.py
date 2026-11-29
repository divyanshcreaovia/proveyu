def solve(nums):
    w = 0
    for x in nums:
        if w < 2 or nums[w - 2] != x:
            nums[w] = x
            w += 1
    return nums[:w]
