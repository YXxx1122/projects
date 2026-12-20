from deepeval.dataset import EvaluationDataset, Golden
from deepeval.test_case import ToolCall

dataset = EvaluationDataset(
    goldens=[
        # 取消 PENDING 订单
        Golden(
            input="I need to cancel my booking number 7.",
            expected_output="[Proposal] type=CANCEL bookingId=7",
        ),
        Golden(
            input="Please cancel booking 10 for me.",
            expected_output="[Proposal] type=CANCEL bookingId=10",
        ),
        Golden(
            input="Change of plans — I want to cancel order 9.",
            expected_output="[Proposal] type=CANCEL bookingId=9",
        ),

        # 取消但没给 ID
        Golden(
            input="I want to cancel my reservation.",
            expected_output=(
                "I'm sorry to hear you need to cancel."
                "To help me locate the correct reservation, could you please provide the booking ID? "
                "Alternatively, if you're not sure, I can pull up your booking history so you can tell me which one you'd like to cancel."
            ),
        ),

        # 模糊指代
        Golden(
            input="Cancel my last booking.",
            expected_output=(
                "I'd be happy to assist with the cancellation. "
                "Just to make sure I cancel the right one — could you confirm the booking ID you're referring to? "
            ),
        ),
    ]

)