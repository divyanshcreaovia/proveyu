def solve(nums):
    far = 0
    for i, x in enumerate(nums):
        if i > far:
            return False
        if i + x > far:
            far = i + x
    return True
