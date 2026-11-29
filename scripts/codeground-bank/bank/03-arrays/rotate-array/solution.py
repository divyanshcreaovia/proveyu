def solve(nums, k):
    n = len(nums)
    k %= n
    return nums[n - k:] + nums[:n - k]
