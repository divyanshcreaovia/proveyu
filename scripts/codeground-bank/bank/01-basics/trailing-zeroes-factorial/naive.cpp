int solve(int n) {
    int count = 0;
    for (int i = 1; i <= n; i++)
        for (int m = i; m % 5 == 0; m /= 5) count++;
    return count;
}
