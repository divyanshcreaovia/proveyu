def solve(left, right):
    acc = left
    x = left + 1
    while x <= right and acc:
        acc &= x
        x += 1
    return acc
