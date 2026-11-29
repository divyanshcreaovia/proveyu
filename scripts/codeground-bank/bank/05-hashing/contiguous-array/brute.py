def solve(nums):
    best = 0
    for i in range(len(nums)):
        ones = zeros = 0
        for j in range(i, len(nums)):
            if nums[j] == 1:
                ones += 1
            else:
                zeros += 1
            if ones == zeros:
                best = max(best, j - i + 1)
    return best
