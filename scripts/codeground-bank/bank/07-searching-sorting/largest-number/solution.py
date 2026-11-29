from functools import cmp_to_key


def solve(nums):
    s = [str(x) for x in nums]
    s.sort(key=cmp_to_key(lambda x, y: -1 if x + y > y + x else (1 if x + y < y + x else 0)))
    ans = "".join(s)
    return "0" if ans[0] == "0" else ans
