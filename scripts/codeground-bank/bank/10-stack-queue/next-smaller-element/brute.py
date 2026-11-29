def solve(nums):
    res = []
    for i in range(len(nums)):
        ans = -1
        for j in range(i + 1, len(nums)):
            if nums[j] < nums[i]:
                ans = nums[j]
                break
        res.append(ans)
    return res
