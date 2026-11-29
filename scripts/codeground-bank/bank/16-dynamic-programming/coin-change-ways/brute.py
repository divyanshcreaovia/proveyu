import sys
from functools import lru_cache


def solve(coins, amount):
    sys.setrecursionlimit(20000)

    @lru_cache(None)
    def count(i, left):  # combinations of coins[i:] that make left
        if left == 0:
            return 1
        if i == len(coins):
            return 0
        total = 0
        k = 0
        while k * coins[i] <= left:  # use coins[i] exactly k times
            total += count(i + 1, left - k * coins[i])
            k += 1
        return total

    return count(0, amount)
