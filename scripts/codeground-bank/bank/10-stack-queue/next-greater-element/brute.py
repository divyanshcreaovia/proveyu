def solve(nums):
    res = []
    for i in range(len(nums)):
        greater = [x for x in nums[i + 1:] if x > nums[i]]
        res.append(greater[0] if greater else -1)
    return res
