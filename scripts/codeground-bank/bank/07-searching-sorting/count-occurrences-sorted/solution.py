from bisect import bisect_left, bisect_right


def solve(nums, x):
    return bisect_right(nums, x) - bisect_left(nums, x)
