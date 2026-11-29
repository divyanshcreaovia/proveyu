from functools import lru_cache


def solve(nums):
    n = len(nums)

    @lru_cache(None)
    def best(i, first_taken, prev_taken):
        # most money from houses i..n-1, knowing whether house 0 and house i-1 were robbed
        if i == n:
            return 0
        res = best(i + 1, first_taken, False)
        if not prev_taken and not (i == n - 1 and first_taken and n > 1):
            res = max(res, nums[i] + best(i + 1, first_taken or i == 0, True))
        return res

    return best(0, False, False)
