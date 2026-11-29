def solve(cardPoints, k):
    n = len(cardPoints)
    return max(sum(cardPoints[:i]) + sum(cardPoints[n - (k - i):]) for i in range(k + 1))
