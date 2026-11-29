def solve(nums, k):
    left = 0
    zeros = 0
    for x in nums:
        if x == 0:
            zeros += 1
        if zeros > k:
            if nums[left] == 0:
                zeros -= 1
            left += 1
    return len(nums) - left
