int solve(int n) {
    int rev = 0;
    while (n != 0) {
        int d = n % 10;  // keeps the sign of n
        n /= 10;
        if (rev > INT_MAX / 10 || (rev == INT_MAX / 10 && d > 7)) return 0;
        if (rev < INT_MIN / 10 || (rev == INT_MIN / 10 && d < -8)) return 0;
        rev = rev * 10 + d;
    }
    return rev;
}
