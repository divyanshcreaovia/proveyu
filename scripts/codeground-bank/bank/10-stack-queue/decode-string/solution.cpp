string decode(const string& s, size_t& i) {
    string out;
    while (i < s.size() && s[i] != ']') {
        if (isdigit(s[i])) {
            int k = 0;
            while (isdigit(s[i])) k = k * 10 + (s[i++] - '0');
            i++;  // '['
            string inner = decode(s, i);
            i++;  // ']'
            while (k--) out += inner;
        } else {
            out += s[i++];
        }
    }
    return out;
}

string solve(string s) {
    size_t i = 0;
    return decode(s, i);
}
