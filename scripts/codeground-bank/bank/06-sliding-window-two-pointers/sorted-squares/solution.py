def solve(nums):
    n = len(nums)
    out = [0] * n
    i, j = 0, n - 1
    for pos in range(n - 1, -1, -1):
        a, b = nums[i] * nums[i], nums[j] * nums[j]
        if a > b:
            out[pos] = a
            i += 1
        else:
            out[pos] = b
            j -= 1
    return out
