def solve(nums):
    n = len(nums)
    res = []
    for i in range(n):
        walk = [nums[(i + d) % n] for d in range(1, n)]
        greater = [x for x in walk if x > nums[i]]
        res.append(greater[0] if greater else -1)
    return res
