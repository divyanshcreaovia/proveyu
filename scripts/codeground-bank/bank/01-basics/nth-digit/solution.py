def solve(n):
    digits, count, start = 1, 9, 1
    while n > digits * count:
        n -= digits * count
        digits += 1
        count *= 10
        start *= 10
    number = start + (n - 1) // digits
    return int(str(number)[(n - 1) % digits])
