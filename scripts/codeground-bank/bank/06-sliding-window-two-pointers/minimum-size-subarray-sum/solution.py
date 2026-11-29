def solve(target, nums):
    best = len(nums) + 1
    s = 0
    left = 0
    for right, x in enumerate(nums):
        s += x
        while s >= target:
            if right - left + 1 < best:
                best = right - left + 1
            s -= nums[left]
            left += 1
    return 0 if best > len(nums) else best
