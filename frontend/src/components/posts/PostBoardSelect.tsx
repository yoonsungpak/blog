export type PostBoardOption = { id: number; name: string; url: string };

export default function PostBoardSelect({ id, boards, selectedId }: {
    id: string;
    boards: PostBoardOption[];
    selectedId?: number;
}) {
    return (
        <div>
            <label htmlFor={id} className="form-label">게시판</label>
            <select id={id} name="board_id" className="form-select" required defaultValue={selectedId ?? ""}>
                <option value="" disabled>게시판을 선택해 주세요</option>
                {boards.map((board) => <option key={board.id} value={board.id}>{board.name}</option>)}
            </select>
        </div>
    );
}
