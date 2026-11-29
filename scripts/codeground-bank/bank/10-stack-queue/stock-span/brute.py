def solve(prices):
    res = []
    for i in range(len(prices)):
        j = i
        while j >= 0 and prices[j] <= prices[i]:
            j -= 1
        res.append(i - j)
    return res
