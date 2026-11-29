def solve(nums):
    # try every position from the right: the prefix stays, position i takes the smallest larger value from the suffix,
    # and the rest is sorted ascending. The rightmost position where that is possible gives the next arrangement.
    n = len(nums)
    for i in range(n - 2, -1, -1):
        bigger = [x for x in nums[i + 1:] if x > nums[i]]
        if bigger:
            v = min(bigger)
            rest = nums[i:]
            rest.remove(v)
            return nums[:i] + [v] + sorted(rest)
    return sorted(nums)
