int solve(int n) {
    long long m = n, len = 1, cnt = 9, first = 1;
    while (m > len * cnt) {
        m -= len * cnt;
        len++;
        cnt *= 10;
        first *= 10;
    }
    long long num = first + (m - 1) / len;
    int pos = (int)((m - 1) % len);
    for (int i = 0; i < len - 1 - pos; i++) num /= 10;
    return (int)(num % 10);
}
