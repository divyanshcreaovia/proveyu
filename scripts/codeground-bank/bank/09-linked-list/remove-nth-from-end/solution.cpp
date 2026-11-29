ListNode* solve(ListNode* head, int n) {
    int len = 0;
    for (ListNode* p = head; p; p = p->next) len++;
    int idx = len - n;
    if (idx == 0) return head->next;
    ListNode* p = head;
    for (int i = 0; i < idx - 1; i++) p = p->next;
    p->next = p->next->next;
    return head;
}
