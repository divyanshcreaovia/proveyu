ListNode* solve(ListNode* l1, ListNode* l2) {
    vector<int> a, b, c;
    for (; l1; l1 = l1->next) a.push_back(l1->val);
    for (; l2; l2 = l2->next) b.push_back(l2->val);
    int carry = 0;
    for (size_t i = 0; i < max(a.size(), b.size()) || carry; i++) {
        int s = carry + (i < a.size() ? a[i] : 0) + (i < b.size() ? b[i] : 0);
        c.push_back(s % 10);
        carry = s / 10;
    }
    ListNode dummy(0);
    ListNode* t = &dummy;
    for (int d : c) { t->next = new ListNode(d); t = t->next; }
    return dummy.next;
}
