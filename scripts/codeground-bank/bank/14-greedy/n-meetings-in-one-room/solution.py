def solve(start, end):
    order = sorted(range(len(start)), key=lambda i: end[i])
    last = -1
    count = 0
    for i in order:
        if start[i] > last:
            count += 1
            last = end[i]
    return count
