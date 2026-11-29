ListNode* solve(ListNode* head, int x) {
    vector<ListNode*> a, b;
    for (ListNode* p = head; p; p = p->next) (p->val < x ? a : b).push_back(p);
    a.insert(a.end(), b.begin(), b.end());
    ListNode dummy(0);
    ListNode* t = &dummy;
    for (ListNode* p : a) { t->next = p; t = p; }
    t->next = nullptr;
    return dummy.next;
}
