from bisect import bisect_right


def solve(nums, threshold):
    # ceil(x / d) = how many of 0, d, 2d, ... are below x, so the sum is a count over the multiples of d.
    # The sum is at least sum(nums) / d, so no d below sum(nums) / threshold can work: try every d upward from there.
    a = sorted(nums)
    n = len(a)
    d = max(1, -(-sum(a) // threshold))
    while True:
        total, j = 0, 0
        while j * d < a[-1]:
            total += n - bisect_right(a, j * d)
            j += 1
        if total <= threshold:
            return d
        d += 1
