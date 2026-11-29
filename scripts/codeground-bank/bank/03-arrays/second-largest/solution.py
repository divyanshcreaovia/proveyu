def solve(nums):
    first = second = -1
    for x in nums:
        if x > first:
            first, second = x, first
        elif first > x > second:
            second = x
    return second
