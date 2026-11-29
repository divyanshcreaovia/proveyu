def solve(nums):
    skip, take = 0, 0  # best so far without / with robbing the previous house
    for x in nums:
        skip, take = max(skip, take), skip + x
    return max(skip, take)
